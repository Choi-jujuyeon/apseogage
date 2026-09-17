package com.ssafy.apseogage.financial.twin.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/** Stateless, Seoul-calendar forecast over frozen source-day aggregates. */
public final class RevenueForecaster {
	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final String VERSION = "revenue-v1-56d-8w-phi0.8";

	/** Seasonal values are approved nonnegative multipliers, not percentage changes. */
	public Forecast forecast(Instant asOf, List<SalesDay> days, Map<Integer, BigDecimal> approvedSeasonality) {
		return forecastDaily(asOf, days, approvedSeasonality, null, List.of()).forecast();
	}

	/** The daily ledger and month totals share one model selection and one rounding pass. */
	public DailyForecast forecastDaily(Instant asOf, List<SalesDay> days, Map<Integer, BigDecimal> approvedSeasonality,
			BigDecimal approvedGrowth, List<LocalDate> confirmedClosedDates) {
		if (approvedGrowth != null && (approvedGrowth.compareTo(BigDecimal.ONE.negate()) <= 0 || approvedGrowth.compareTo(BigDecimal.ONE) > 0))
			throw new IllegalArgumentException("Invalid approved monthly growth");
		Set<LocalDate> closed = Set.copyOf(confirmedClosedDates);
		Objects.requireNonNull(asOf, "asOf");
		Objects.requireNonNull(days, "days");
		Objects.requireNonNull(approvedSeasonality, "approvedSeasonality");
		approvedSeasonality.forEach((month, factor) -> {
			if (month == null || month < 1 || month > 12 || factor == null || factor.signum() < 0) {
				throw new IllegalArgumentException("Seasonality requires month 1..12 and a nonnegative multiplier");
			}
		});
		var all = new TreeMap<LocalDate, SalesDay>();
		for (SalesDay day : days) {
			Objects.requireNonNull(day, "sales day");
			if (all.putIfAbsent(day.date(), day) != null) {
				throw new IllegalArgumentException("Duplicate sales date: " + day.date());
			}
		}
		LocalDate today = asOf.atZone(SEOUL).toLocalDate();
		var known = knownDays(all, today, asOf);
		YearMonth base = YearMonth.from(today);
		boolean currentComplete = completeRange(known, base.atDay(1), today);
		var limitations = new LinkedHashSet<String>();
		limitations.add("TWELVE_MONTH_ACCURACY_NOT_VALIDATED");
		limitations.add("FUTURE_OPEN_DAYS_UNKNOWN_CALENDAR_APPROXIMATION");
		if (!approvedSeasonality.isEmpty()) {
			limitations.add("APPROVED_SEASONALITY_APPLIED");
			limitations.add("SEASONALITY_NOT_HISTORICALLY_VALIDATED");
		}
		var fits = RevenueModels.fit(known, today);
		if (fits.isEmpty()) {
			limitations.add("NO_OBSERVED_OPEN_SALES_DAYS");
			return new DailyForecast(new Forecast(List.of(), VERSION, "RECENT_LEVEL", "LOW", List.copyOf(limitations),
					currentComplete, null, null, List.of(), "NO_TRAINING_BASIS"), List.of());
		}
		if (known.values().stream().anyMatch(day -> day.open() && !day.complete()
				&& day.date().isBefore(today) && !day.date().isBefore(today.minusDays(56)))) {
			limitations.add("PARTIAL_OBSERVATION_APPROXIMATION");
		}
		var validation = validate(all, known, today, fits.size() == 3, limitations);
		String selected = "RECENT_LEVEL";
		String reason = "INSUFFICIENT_COMMON_VALIDATION_MONTHS";
		if (!validation.isEmpty() && validation.getFirst().folds().size() >= 2) {
			ModelValidation best = validation.getFirst();
			for (var candidate : validation) {
				if (candidate.mae().compareTo(best.mae()) < 0) {
					best = candidate;
				}
			}
			selected = best.model();
			reason = "LOWEST_COMMON_MONTH_MAE_SIMPLE_MODEL_TIE_BREAK";
		} else {
			limitations.add(reason);
		}
		var chosen = fits.get(approvedGrowth == null ? selected : "RECENT_LEVEL");
		if (approvedGrowth != null) {
			selected = "USER_APPROVED_RECENT_LEVEL";
			reason = "USER_APPROVED_GROWTH_REPLACES_SYSTEM_TREND";
			limitations.add("APPROVED_GROWTH_NOT_HISTORICALLY_VALIDATED");
			limitations.add("VALIDATION_DESCRIBES_UNMODIFIED_SYSTEM_MODELS");
		}
		if (!closed.isEmpty()) limitations.add("USER_APPROVED_CLOSED_DATES");
		if (!currentComplete) {
			limitations.add("CURRENT_MONTH_ACTUALS_INCOMPLETE");
		}
		var months = new ArrayList<RevenueMonth>();
		var daily = new ArrayList<RevenueDay>();
		for (int offset = 0; offset < 12; offset++) {
			YearMonth month = base.plusMonths(offset);
			long actual = 0;
			long remaining = 0;
			for (LocalDate date = month.atDay(1); !date.isAfter(month.atEndOfMonth()); date = date.plusDays(1)) {
				long beforeActual = actual, beforeRemaining = remaining;
				BigDecimal factor = approvedSeasonality.getOrDefault(date.getMonthValue(), BigDecimal.ONE);
				if (approvedGrowth != null) factor = factor.multiply(BigDecimal.ONE.add(approvedGrowth).pow(offset));
				SalesDay current = date.equals(today) ? known.get(date) : null;
				boolean needsPrediction = date.isAfter(today) || date.equals(today) && (current == null || current.open() && current.complete());
				long expected = !needsPrediction || closed.contains(date) ? 0 : predicted(chosen, date, Map.of(date.getMonthValue(), factor));
				if (date.isBefore(today)) {
					SalesDay observed = known.get(date);
					if (observed != null) actual = Math.addExact(actual, observed.revenue());
				} else if (date.equals(today)) {
					SalesDay observed = known.get(date);
					if (observed == null) {
						limitations.add("CURRENT_DAY_COVERAGE_UNKNOWN");
						limitations.add("CURRENT_DAY_FULL_DAY_APPROXIMATION");
						remaining = Math.addExact(remaining, expected);
					} else {
						actual = Math.addExact(actual, observed.revenue());
						if (observed.complete()) {
							limitations.add("INTRADAY_PATTERN_NOT_MODELED");
							if (observed.open()) {
								remaining = Math.addExact(remaining, Math.max(0, Math.subtractExact(expected, observed.revenue())));
							}
						} else {
							limitations.add("CURRENT_DAY_COVERAGE_UNKNOWN");
						}
					}
				} else {
					remaining = Math.addExact(remaining, expected);
				}
				daily.add(new RevenueDay(date, Math.subtractExact(actual, beforeActual), Math.subtractExact(remaining, beforeRemaining)));
			}
			months.add(new RevenueMonth(month, Math.addExact(actual, remaining), actual, remaining));
		}
		LocalDate firstKnown = known.firstKey();
		boolean sufficientHistory = ChronoUnit.DAYS.between(firstKnown, today) >= 90
				&& completeRange(known, firstKnown, today.minusDays(1));
		if (!sufficientHistory) limitations.add("SHORT_OR_INCOMPLETE_HISTORY");
		String confidence = sufficientHistory && currentComplete && !validation.isEmpty()
				&& validation.getFirst().folds().size() >= 2 && approvedSeasonality.isEmpty() && approvedGrowth == null && closed.isEmpty() ? "MEDIUM" : "LOW";
		return new DailyForecast(new Forecast(months, VERSION, selected, confidence, List.copyOf(limitations), currentComplete,
				chosen.from(), chosen.through(), validation, reason), daily);
	}

	private static TreeMap<LocalDate, SalesDay> knownDays(Map<LocalDate, SalesDay> all, LocalDate today, Instant cutoff) {
		var known = new TreeMap<LocalDate, SalesDay>();
		all.forEach((date, day) -> {
			if (!date.isAfter(today) && !day.knownAt().isAfter(cutoff)) known.put(date, day);
		});
		return known;
	}

	private static List<ModelValidation> validate(Map<LocalDate, SalesDay> all, Map<LocalDate, SalesDay> known,
			LocalDate today, boolean allCurrentlyEligible, Set<String> limitations) {
		if (!allCurrentlyEligible) {
			limitations.add("CANDIDATE_HISTORY_REQUIREMENTS_NOT_MET");
			return List.of();
		}
		var folds = new TreeMap<String, List<ValidationFold>>();
		for (String model : RevenueModels.ORDER) folds.put(model, new ArrayList<>());
		for (int offset = 3; offset >= 1; offset--) {
			YearMonth month = YearMonth.from(today).minusMonths(offset);
			if (!completeRange(known, month.atDay(1), month.atEndOfMonth())) {
				limitations.add("VALIDATION_MONTH_ACTUALS_INCOMPLETE");
				continue;
			}
			Instant origin = month.atDay(1).atStartOfDay(SEOUL).toInstant();
			var training = knownDays(all, month.atDay(1).minusDays(1), origin);
			var candidates = RevenueModels.fit(training, month.atDay(1));
			if (candidates.size() != 3 || !completeRange(training, month.atDay(1).minusDays(56), month.atDay(1).minusDays(1))) {
				limitations.add("HISTORICAL_ORIGIN_TRAINING_INSUFFICIENT");
				continue;
			}
			long actual = 0;
			for (LocalDate date = month.atDay(1); !date.isAfter(month.atEndOfMonth()); date = date.plusDays(1)) {
				actual = Math.addExact(actual, known.get(date).revenue());
			}
			for (String model : RevenueModels.ORDER) {
				var fit = candidates.get(model);
				long predicted = 0;
				for (LocalDate date = month.atDay(1); !date.isAfter(month.atEndOfMonth()); date = date.plusDays(1)) {
					predicted = Math.addExact(predicted, predicted(fit, date, Map.of()));
				}
				folds.get(model).add(new ValidationFold(month, actual, predicted, fit.from(), fit.through()));
			}
		}
		var result = new ArrayList<ModelValidation>();
		for (String model : RevenueModels.ORDER) {
			var modelFolds = folds.get(model);
			if (modelFolds.isEmpty()) continue;
			BigDecimal error = BigDecimal.ZERO;
			BigDecimal denominator = BigDecimal.ZERO;
			for (var fold : modelFolds) {
				error = error.add(BigDecimal.valueOf(fold.predictedRevenue()).subtract(BigDecimal.valueOf(fold.actualRevenue())).abs());
				denominator = denominator.add(BigDecimal.valueOf(fold.actualRevenue()).abs());
			}
			result.add(new ModelValidation(model, modelFolds, RevenueModels.divide(error, BigDecimal.valueOf(modelFolds.size())),
					denominator.signum() > 0 ? RevenueModels.divide(error, denominator) : null));
		}
		return List.copyOf(result);
	}

	private static boolean completeRange(Map<LocalDate, SalesDay> known, LocalDate first, LocalDate last) {
		for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
			SalesDay day = known.get(date);
			if (day == null || !day.complete()) return false;
		}
		return true;
	}

	private static long predicted(RevenueModels.Fit fit, LocalDate date, Map<Integer, BigDecimal> factors) {
		return fit.daily().apply(date).max(BigDecimal.ZERO)
				.multiply(factors.getOrDefault(date.getMonthValue(), BigDecimal.ONE))
				.setScale(0, RoundingMode.HALF_UP).longValueExact();
	}

	/** complete is attested aggregate coverage; knownAt is first availability, not row existence proof. */
	public record SalesDay(LocalDate date, long revenue, boolean complete, boolean open, Instant knownAt) {
		public SalesDay {
			Objects.requireNonNull(date, "date");
			Objects.requireNonNull(knownAt, "knownAt");
		}
	}
	/** actualRevenue is the observed sum; consult Forecast.currentMonthComplete for coverage. */
	public record RevenueMonth(YearMonth month, long revenue, long actualRevenue, long remainingRevenue) { }
	public record RevenueDay(LocalDate date, long actualRevenue, long remainingRevenue) { }
	public record DailyForecast(Forecast forecast, List<RevenueDay> days) {
		public DailyForecast { days = List.copyOf(days); }
	}
	public record Forecast(List<RevenueMonth> months, String modelVersion, String model, String confidence,
			List<String> limitations, boolean currentMonthComplete, LocalDate trainingFrom, LocalDate trainingThrough,
			List<ModelValidation> validation, String selectionReason) {
		public Forecast {
			months = List.copyOf(months);
			limitations = List.copyOf(limitations);
			validation = List.copyOf(validation);
		}
	}
	public record ValidationFold(YearMonth month, long actualRevenue, long predictedRevenue,
			LocalDate trainingFrom, LocalDate trainingThrough) { }
	/** WAPE is a ratio (not a percentage); null only when sum(abs(actual)) is zero. */
	public record ModelValidation(String model, List<ValidationFold> folds, BigDecimal mae, BigDecimal wape) {
		public ModelValidation {
			folds = List.copyOf(folds);
		}
	}
}
