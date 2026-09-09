package com.ssafy.apseogage.financial.integration.infrastructure.seed;

import com.ssafy.apseogage.financial.integration.domain.AccountRef;
import com.ssafy.apseogage.financial.integration.domain.AccountType;
import com.ssafy.apseogage.financial.integration.domain.Direction;
import com.ssafy.apseogage.financial.integration.domain.MaskingRules;
import com.ssafy.apseogage.financial.integration.domain.NormalizedAccount;
import com.ssafy.apseogage.financial.integration.domain.NormalizedLoanAccount;
import com.ssafy.apseogage.financial.integration.domain.NormalizedPosDailySales;
import com.ssafy.apseogage.financial.integration.domain.NormalizedSettlementExpectation;
import com.ssafy.apseogage.financial.integration.domain.NormalizedTransaction;
import com.ssafy.apseogage.financial.integration.domain.PaymentChannel;
import com.ssafy.apseogage.financial.integration.domain.PosPaymentMethod;
import com.ssafy.apseogage.financial.integration.domain.ProviderCode;
import com.ssafy.apseogage.financial.integration.domain.SecretText;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 12개월 Seed 픽스처 (FR-DATA-021, FR-DATA-022).
 *
 * <p>실제 금융·POS 연동이 불가능한 시연 환경에서 <b>같은 내부 계약</b>으로 전체 흐름을
 * 재현하기 위한 비식별 데이터다. Mock Adapter 3종이 모두 이 데이터셋을 쓴다.
 *
 * <h2>결정성</h2>
 * 난수는 {@code (businessId, SEED_VERSION)} 으로 시드된 {@link Random} 하나뿐이고
 * 생성 순서가 고정되어 있다. 즉 <b>같은 사업장 · 같은 기준월이면 항상 같은 데이터</b>다.
 * 이것이 "같은 데이터를 두 번 처리해도 건수와 합계가 증가하지 않는다"(FR-DATA-011)를
 * Mock 경로에서도 검증할 수 있게 한다.
 *
 * <p>기준월은 생성 시점의 "지난달 말일" 이다. 날짜가 바뀌면 창이 한 칸 밀린다 —
 * 날짜 고정 골든 데이터셋은 INF-003 이 따로 관리한다.
 *
 * <h2>포함하는 것</h2>
 * FR-DATA-022 가 요구하는 다섯 가지를 모두 넣는다.
 * <ul>
 *   <li>매출 — 일자·결제수단별 POS 매출 (카드/현금/간편결제/배달앱)</li>
 *   <li>정산 — 카드 주 단위, 배달 월 2회 정산 예정</li>
 *   <li>계좌 입출금 — 정산 입금과 아래 지출의 실제 출금</li>
 *   <li>반복비 — 임대료(매월 25일) · 인건비(매월 10일) · 공과금(매월 15일)</li>
 *   <li>일회성 지출 — 분기마다 설비 구매 1건</li>
 * </ul>
 */
public final class SeedDataset {

	/** 픽스처 버전. 데이터 생성 규칙을 바꾸면 올린다 (FR-DATA-022 "버전을 관리"). */
	public static final String SEED_VERSION = "seed-v1";

	/** 목표 수집 기간 (FR-DATA-002). */
	public static final int MONTHS = 12;

	private static final ZoneId KST = ZoneId.of("Asia/Seoul");
	private static final String STORE_CODE = "SEED-STORE-01";

	private final Long businessId;
	private final LocalDate firstDay;
	private final LocalDate lastDay;

	private final List<NormalizedPosDailySales> dailySales = new ArrayList<>();
	private final List<NormalizedSettlementExpectation> cardSettlements = new ArrayList<>();
	private final List<NormalizedSettlementExpectation> deliverySettlements = new ArrayList<>();
	private final List<NormalizedTransaction> transactions = new ArrayList<>();

	private SeedDataset(Long businessId, LocalDate anchorMonthEnd) {
		this.businessId = businessId;
		this.lastDay = anchorMonthEnd;
		this.firstDay = anchorMonthEnd.withDayOfMonth(1).minusMonths(MONTHS - 1L);
		generate();
	}

	/**
	 * @param anchorMonthEnd 12개월 창의 마지막 날. 보통 "지난달 말일"
	 */
	public static SeedDataset of(Long businessId, LocalDate anchorMonthEnd) {
		return new SeedDataset(businessId, anchorMonthEnd);
	}

	// ────────────────────────────────────────────────────────────
	// 생성

	private void generate() {
		Random random = new Random(seedOf(businessId));
		long balance = 3_500_000L;

		Map<LocalDate, Long> cardSalesByDay = new LinkedHashMap<>();
		Map<LocalDate, Long> deliverySalesByDay = new LinkedHashMap<>();

		for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
			boolean closed = day.getDayOfWeek() == DayOfWeek.MONDAY;
			if (closed) {
				dailySales.add(sales(day, PosPaymentMethod.CARD, 0, 0, 0, 0, false));
				continue;
			}

			// 주말에 더 팔린다. 시연 데이터가 요일 패턴을 갖게 한다 (FR-SIM 계열 백테스트 입력).
			double weekendBoost = switch (day.getDayOfWeek()) {
				case SATURDAY, SUNDAY -> 1.35;
				case FRIDAY -> 1.15;
				default -> 1.0;
			};

			long card = round(520_000 * weekendBoost * jitter(random));
			long cash = round(110_000 * weekendBoost * jitter(random));
			long easyPay = round(180_000 * weekendBoost * jitter(random));
			long delivery = round(240_000 * weekendBoost * jitter(random));

			long cardCancel = random.nextInt(20) == 0 ? round(card * 0.05) : 0;
			long deliveryRefund = random.nextInt(25) == 0 ? round(delivery * 0.08) : 0;

			dailySales.add(sales(day, PosPaymentMethod.CARD, card, cardCancel, 0, 34 + random.nextInt(14), true));
			dailySales.add(sales(day, PosPaymentMethod.CASH, cash, 0, 0, 9 + random.nextInt(6), true));
			dailySales.add(sales(day, PosPaymentMethod.EASY_PAY, easyPay, 0, 0, 12 + random.nextInt(8), true));
			dailySales.add(sales(day, PosPaymentMethod.DELIVERY_APP, delivery, 0, deliveryRefund,
					11 + random.nextInt(9), true));

			cardSalesByDay.put(day, card - cardCancel + easyPay);
			deliverySalesByDay.put(day, delivery - deliveryRefund);
		}

		balance = generateCardSettlements(cardSalesByDay, balance);
		balance = generateDeliverySettlements(deliverySalesByDay, balance);
		generateRecurringCosts(random, balance);

		// 거래는 시간 순으로 준다. 잔액 누적 검증이 순서를 전제한다.
		transactions.sort((a, b) -> a.occurredAt().compareTo(b.occurredAt()));
		rewriteRunningBalance();
	}

	/** 카드·간편결제 정산 — 매주 월요일에 직전 주(월~일) 매출을 정산한다. */
	private long generateCardSettlements(Map<LocalDate, Long> salesByDay, long balance) {
		Map<LocalDate, long[]> weekly = new LinkedHashMap<>();
		salesByDay.forEach((day, gross) -> {
			LocalDate weekStart = day.with(DayOfWeek.MONDAY);
			long[] bucket = weekly.computeIfAbsent(weekStart, k -> new long[] { 0 });
			bucket[0] += gross;
		});

		for (Map.Entry<LocalDate, long[]> entry : weekly.entrySet()) {
			LocalDate weekStart = entry.getKey();
			long gross = entry.getValue()[0];
			if (gross <= 0) {
				continue;
			}
			// 가맹점 수수료 2.1% (부가세 포함 개념 단일 공제)
			long deduction = round(gross * 0.021);
			long net = gross - deduction;
			LocalDate paidOn = weekStart.plusDays(9);

			cardSettlements.add(new NormalizedSettlementExpectation(
					businessId, ProviderCode.MOCK, PaymentChannel.CARD,
					"seed-card-" + weekStart,
					null, weekStart, weekStart.plusDays(6),
					gross, deduction, net, atNoon(paidOn),
					Map.of("가맹점수수료", deduction)));

			if (!paidOn.isAfter(lastDay)) {
				balance += net;
				transactions.add(deposit(paidOn, net, "카드정산 입금", "카드정산"));
			}
		}
		return balance;
	}

	/** 배달 정산 — 매월 5일·20일에 직전 반달 매출을 정산한다. */
	private long generateDeliverySettlements(Map<LocalDate, Long> salesByDay, long balance) {
		Map<LocalDate, long[]> halves = new LinkedHashMap<>();
		salesByDay.forEach((day, gross) -> {
			LocalDate key = day.getDayOfMonth() <= 15 ? day.withDayOfMonth(1) : day.withDayOfMonth(16);
			halves.computeIfAbsent(key, k -> new long[] { 0 })[0] += gross;
		});

		for (Map.Entry<LocalDate, long[]> entry : halves.entrySet()) {
			LocalDate periodStart = entry.getKey();
			long gross = entry.getValue()[0];
			if (gross <= 0) {
				continue;
			}
			LocalDate periodEnd = periodStart.getDayOfMonth() == 1
					? periodStart.withDayOfMonth(15)
					: periodStart.withDayOfMonth(periodStart.lengthOfMonth());

			// 공제 성분을 분리해 보존한다 (field-mapping §8) — 합계만 남기면 근거를 볼 수 없다.
			long brokerage = round(gross * 0.068);
			long payment = round(gross * 0.030);
			long deliveryFee = round(gross * 0.090);
			long deduction = brokerage + payment + deliveryFee;
			long net = gross - deduction;
			LocalDate paidOn = periodEnd.plusDays(5);

			deliverySettlements.add(new NormalizedSettlementExpectation(
					businessId, ProviderCode.MOCK, PaymentChannel.DELIVERY,
					"seed-delivery-" + periodStart,
					null, periodStart, periodEnd,
					gross, deduction, net, atNoon(paidOn),
					Map.of("중개이용료", brokerage, "결제정산이용료", payment, "배달비", deliveryFee)));

			if (!paidOn.isAfter(lastDay)) {
				balance += net;
				transactions.add(deposit(paidOn, net, "배달정산 입금", "배달정산"));
			}
		}
		return balance;
	}

	/** 반복비 3종 + 분기 1회 설비 구매. */
	private void generateRecurringCosts(Random random, long balance) {
		for (LocalDate month = firstDay; !month.isAfter(lastDay); month = month.plusMonths(1)) {
			addIfWithin(withDay(month, 10), 4_200_000L, "인건비 이체", "인건비");
			addIfWithin(withDay(month, 15), 380_000L + random.nextInt(120_000), "공과금 자동이체", "공과금");
			addIfWithin(withDay(month, 25), 1_800_000L, "임대료 이체", "임대료");
			addIfWithin(withDay(month, 5), 2_600_000L + random.nextInt(400_000), "식자재 결제", "식자재");

			if (month.getMonthValue() % 3 == 0) {
				addIfWithin(withDay(month, 18), 1_150_000L + random.nextInt(600_000), "주방설비 구매", "설비");
			}
		}
	}

	private void addIfWithin(LocalDate day, long amount, String summary, String category) {
		if (day.isBefore(firstDay) || day.isAfter(lastDay)) {
			return;
		}
		transactions.add(withdrawal(day, amount, summary, category));
	}

	/**
	 * 잔액 누적을 시간 순으로 다시 계산한다.
	 *
	 * <p>실제 제공자의 {@code transactionAfterBalance} 와 같은 의미의 값이어야
	 * PoC 5번(잔액 정합성)과 같은 검증을 Mock 에도 적용할 수 있다.
	 */
	private void rewriteRunningBalance() {
		long running = 3_500_000L;
		for (int i = 0; i < transactions.size(); i++) {
			NormalizedTransaction tx = transactions.get(i);
			running += tx.direction() == Direction.IN ? tx.amount() : -tx.amount();
			Map<String, Object> metadata = new LinkedHashMap<>(tx.metadata());
			metadata.put("balanceAfter", running);
			transactions.set(i, new NormalizedTransaction(tx.businessId(), tx.provider(), tx.externalAccountId(),
					tx.externalRecordId(), tx.occurredAt(), tx.direction(), tx.amount(), running,
					tx.description(), tx.counterpartyName(), metadata));
		}
	}

	// ────────────────────────────────────────────────────────────
	// 조회

	public LocalDate firstDay() {
		return firstDay;
	}

	public LocalDate lastDay() {
		return lastDay;
	}

	public List<NormalizedPosDailySales> dailySales(LocalDate from, LocalDate to) {
		return dailySales.stream()
				.filter(s -> !s.salesDate().isBefore(from) && !s.salesDate().isAfter(to))
				.toList();
	}

	public List<NormalizedSettlementExpectation> settlements(PaymentChannel channel) {
		return channel == PaymentChannel.DELIVERY ? List.copyOf(deliverySettlements) : List.copyOf(cardSettlements);
	}

	public List<NormalizedTransaction> transactions(LocalDate from, LocalDate to) {
		return transactions.stream()
				.filter(t -> {
					LocalDate day = t.occurredAt().atZoneSameInstant(KST).toLocalDate();
					return !day.isBefore(from) && !day.isAfter(to);
				})
				.toList();
	}

	/** 현금성 계좌 1개. 잔액은 마지막 거래의 누적 잔액과 일치한다. */
	public NormalizedAccount account() {
		long balance = transactions.isEmpty() ? 3_500_000L
				: transactions.get(transactions.size() - 1).balanceAfter();
		return new NormalizedAccount(
				businessId, ProviderCode.MOCK, accountRef(),
				"999", "앞서가게 시연은행", AccountType.CHECKING,
				balance, firstDay.minusYears(2), lastDay, "KRW");
	}

	/**
	 * 계좌번호 원문은 Mock 에서도 만들지 않는다 — 시연 데이터라도 "계좌번호처럼 보이는 값" 이
	 * 로그에 남으면 마스킹 검증이 의미를 잃는다. 고정 더미 번호를 쓰고 같은 규칙으로 가린다.
	 */
	public AccountRef accountRef() {
		String dummy = "9990" + "%012d".formatted(Math.abs(seedOf(businessId)) % 1_000_000_000_000L);
		return new AccountRef("seed-acct-" + businessId, MaskingRules.accountNumber(dummy), SecretText.of(dummy));
	}

	/** 부채 계정 1개 — 현금성 계좌와 상계하지 않는다 (FR-DATA-020). */
	public NormalizedLoanAccount loanAccount() {
		return new NormalizedLoanAccount(
				businessId, ProviderCode.MOCK, "seed-loan-" + businessId, "소상공인 운전자금 대출",
				28_400_000L, new BigDecimal("4.850000"), lastDay.plusYears(3),
				20, 820_000L, withDay(lastDay.plusMonths(1), 20), "원리금균등");
	}

	// ────────────────────────────────────────────────────────────
	// 도우미

	private NormalizedPosDailySales sales(LocalDate day, PosPaymentMethod method, long gross, long cancel,
			long refund, int orderCount, boolean businessDay) {
		return new NormalizedPosDailySales(businessId, ProviderCode.MOCK, STORE_CODE, day, method,
				gross, cancel, refund, gross - cancel - refund, orderCount, businessDay);
	}

	private NormalizedTransaction deposit(LocalDate day, long amount, String summary, String category) {
		return transaction(day, Direction.IN, amount, summary, category);
	}

	private NormalizedTransaction withdrawal(LocalDate day, long amount, String summary, String category) {
		return transaction(day, Direction.OUT, amount, summary, category);
	}

	private NormalizedTransaction transaction(LocalDate day, Direction direction, long amount, String summary,
			String category) {
		// 원본 식별자를 결정적으로 만든다. 두 번 생성해도 같은 값이라 중복 적재가 늘지 않는다.
		String externalRecordId = "seed-%s-%s-%s-%d".formatted(businessId, day, category, amount);
		Map<String, Object> metadata = new LinkedHashMap<>();
		metadata.put("seedVersion", SEED_VERSION);
		metadata.put("seedCategory", category);
		return new NormalizedTransaction(
				businessId, ProviderCode.MOCK, "seed-acct-" + businessId, externalRecordId,
				day.atTime(LocalTime.of(11, 30)).atZone(KST).toOffsetDateTime(),
				direction, amount, null, summary, null, metadata);
	}

	private static OffsetDateTime atNoon(LocalDate day) {
		return day.atTime(LocalTime.NOON).atZone(KST).toOffsetDateTime();
	}

	private static LocalDate withDay(LocalDate month, int day) {
		return month.withDayOfMonth(Math.min(day, month.lengthOfMonth()));
	}

	private static long round(double value) {
		// 원 단위 정수 (FR-NORM-003). 100원 단위로 떨어뜨려 시연 화면의 자릿수를 읽기 쉽게 한다.
		return Math.round(value / 100.0) * 100L;
	}

	private static double jitter(Random random) {
		return 0.85 + random.nextDouble() * 0.30;
	}

	private static long seedOf(Long businessId) {
		return (SEED_VERSION.hashCode() * 31L) + businessId;
	}
}
