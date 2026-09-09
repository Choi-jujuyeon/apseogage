package com.ssafy.apseogage.simulation.run.domain;

import com.ssafy.apseogage.simulation.engine.domain.CashGap;
import com.ssafy.apseogage.simulation.engine.domain.CashflowTimeline;
import com.ssafy.apseogage.simulation.engine.domain.Money;
import com.ssafy.apseogage.simulation.engine.domain.ReserveBreach;
import com.ssafy.apseogage.simulation.engine.domain.SimulationOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Engine 결과 한 벌의 영속 형태 (FR-SIM-005~010, FR-RES-014).
 *
 * <p>모든 금액은 원 단위 정수다 (NFR-001). Engine 값을 <b>그대로</b> 옮긴다 — 여기서 계산하지 않는다.
 * V1 의 CHECK 가 그 원칙을 DB 에서 다시 확인한다:
 * {@code safety_margin = minimum_balance - effective_reserve_amount},
 * {@code maximum_shortfall = GREATEST(0, -minimum_balance)}.
 *
 * <p>Cash Gap(BR-005) 과 최소 유지 잔액 위반(BR-006) 은 <b>다른 컬럼</b>이다. 화면은 둘을 다른 문구로 표시한다.
 */
@Entity
@Table(name = "simulation_result")
public class SimulationResult {

	/** 전 구간 KST — 컬럼은 TIMESTAMPTZ, 기준일은 LocalDate 다. */
	private static final ZoneId KST = ZoneId.of("Asia/Seoul");

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "simulation_result_id", nullable = false)
	private Long simulationResultId;

	@Column(name = "public_id", nullable = false, unique = true, length = 40)
	private String publicId;

	@Column(name = "simulation_run_id", nullable = false)
	private long simulationRunId;

	@Column(name = "first_cash_gap_at")
	private Instant firstCashGapAt;

	@Column(name = "cash_gap_recovery_at")
	private Instant cashGapRecoveryAt;

	@Column(name = "first_reserve_breach_at")
	private Instant firstReserveBreachAt;

	@Column(name = "reserve_recovery_at")
	private Instant reserveRecoveryAt;

	@Column(name = "minimum_balance", nullable = false)
	private long minimumBalance;

	@Column(name = "minimum_balance_at")
	private Instant minimumBalanceAt;

	@Column(name = "maximum_shortfall", nullable = false)
	private long maximumShortfall;

	@Column(name = "safety_margin", nullable = false)
	private long safetyMargin;

	@Column(name = "effective_reserve_amount", nullable = false)
	private long effectiveReserveAmount;

	@Column(name = "ending_balance", nullable = false)
	private long endingBalance;

	/** SAFE / RESERVE_BREACH / CASH_GAP — 화면 첫 문장의 근거. Cash Gap 이 있으면 그것이 우선한다. */
	@Column(name = "risk_verdict", nullable = false, length = 20)
	private String riskVerdict;

	@Column(name = "base_month", nullable = false)
	private LocalDate baseMonth;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected SimulationResult() {
		// JPA
	}

	/**
	 * Engine 결과를 옮긴다. 값을 다시 계산하지 않는다 — Engine 이 Single Source of Truth 다.
	 *
	 * @param minimumReserve 이 Run 에 적용한 최소 유지 잔액. {@code effective_reserve_amount} 로 남는다
	 */
	public static SimulationResult from(String publicId, long simulationRunId, SimulationOutcome outcome,
			Money minimumReserve, LocalDate baseDate, Instant now) {

		SimulationResult r = new SimulationResult();
		r.publicId = publicId;
		r.simulationRunId = simulationRunId;

		var margin = outcome.safetyMargin();
		r.minimumBalance = margin.lowestBalance().won();
		r.minimumBalanceAt = startOfDay(margin.lowestBalanceOn());
		r.safetyMargin = margin.amount().won();
		r.effectiveReserveAmount = minimumReserve.won();
		r.maximumShortfall = outcome.maximumShortfall().won();

		CashGap gap = outcome.cashGap();
		if (gap != null) {
			r.firstCashGapAt = startOfDay(gap.firstOccurredOn());
			r.cashGapRecoveryAt = startOfDay(gap.recoveredOn());
		}
		ReserveBreach breach = outcome.reserveBreach();
		if (breach != null) {
			r.firstReserveBreachAt = startOfDay(breach.firstOccurredOn());
			r.reserveRecoveryAt = startOfDay(breach.recoveredOn());
		}

		List<CashflowTimeline.Point> points = outcome.timeline().points();
		r.endingBalance = points.get(points.size() - 1).closingBalance().won();

		r.riskVerdict = gap != null ? "CASH_GAP" : breach != null ? "RESERVE_BREACH" : "SAFE";
		r.baseMonth = baseDate.withDayOfMonth(1);
		r.createdAt = now;
		return r;
	}

	private static Instant startOfDay(LocalDate date) {
		return date == null ? null : date.atStartOfDay(KST).toInstant();
	}

	public Long getSimulationResultId() {
		return simulationResultId;
	}

	public String getPublicId() {
		return publicId;
	}

	public long getSimulationRunId() {
		return simulationRunId;
	}

	public long getMinimumBalance() {
		return minimumBalance;
	}

	public long getMaximumShortfall() {
		return maximumShortfall;
	}

	public long getSafetyMargin() {
		return safetyMargin;
	}

	public long getEndingBalance() {
		return endingBalance;
	}

	public String getRiskVerdict() {
		return riskVerdict;
	}

	public Instant getFirstCashGapAt() {
		return firstCashGapAt;
	}
}
