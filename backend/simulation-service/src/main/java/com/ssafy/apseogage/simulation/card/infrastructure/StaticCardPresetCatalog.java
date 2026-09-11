package com.ssafy.apseogage.simulation.card.infrastructure;

import com.ssafy.apseogage.simulation.card.domain.CardPreset;
import com.ssafy.apseogage.simulation.card.domain.PresetInputValidator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Fixed internal catalog for the 26 approved common presets. */
@Component
public final class StaticCardPresetCatalog implements PresetInputValidator.CanonicalDefinitionLookup {

	private static final CardPreset.ScheduleConstraints SCHEDULE = new CardPreset.ScheduleConstraints(
			List.of(CardPreset.ScheduleMode.USER_SELECTED, CardPreset.ScheduleMode.AUTO_PLACED), true, 1, 12);
	private static final List<CardPreset.InputDefinition> COMMON_EFFECTS = List.of(
			definition("revenue-rate", CardPreset.EffectRole.BUTTERFLY,
					CardPreset.EffectMeaning.REVENUE_RATE_CHANGE, CardPreset.ValueUnit.RATE,
					CardPreset.AmountMeaning.MONTHLY, CardPreset.Direction.INCREASE,
					CardPreset.RateBasis.BASELINE_REVENUE, false, true),
			definition("expense-rate", CardPreset.EffectRole.BUTTERFLY,
					CardPreset.EffectMeaning.EXPENSE_RATE_CHANGE, CardPreset.ValueUnit.RATE,
					CardPreset.AmountMeaning.MONTHLY, CardPreset.Direction.INCREASE,
					CardPreset.RateBasis.BASELINE_OPERATING_EXPENSE, false, true));

	private static final List<CardPreset> PRESETS = List.of(
			preset("hire-staff", "직원 채용", "people", CardPreset.Category.STAFF,
					resolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.MONTHLY, CardPreset.Direction.INCREASE, null),
					"업무 처리 여력 확대", List.of("run-ads", "launch-new-menu"), List.of(), List.of()),
			preset("hire-part-timer", "알바 채용", "people", CardPreset.Category.STAFF,
					resolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.MONTHLY, CardPreset.Direction.INCREASE, null),
					"피크 시간 대응 여력 확대", List.of("run-ads"), List.of("hire-staff"), List.of()),
			preset("raise-pay", "급여 인상 · 보너스", "people", CardPreset.Category.STAFF,
					unresolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"인력 유지 여건 개선", List.of("hire-staff"), List.of(),
					List.of("월 증액과 일회 보너스의 입력 의미가 합의되지 않았습니다.")),
			preset("change-work-hours", "근무시간 변경", "people", CardPreset.Category.STAFF,
					unresolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.NONE),
					"피크 시간 대응", List.of("hire-part-timer"), List.of(),
					List.of("대상 인건비와 증감 방향을 사용자와 확인해야 합니다.")),
			preset("use-outsourcing", "외주 활용", "people", CardPreset.Category.STAFF,
					resolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.PER_EXECUTION, CardPreset.Direction.INCREASE, null),
					"고정 인력 부담 없이 업무 대응", List.of(), List.of("hire-staff"), List.of()),

			preset("buy-coffee-machine", "커피머신 구매", "store", CardPreset.Category.FACILITY,
					resolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.TOTAL, CardPreset.Direction.INCREASE, null),
					"운영 효율 개선", List.of("hire-staff"), List.of("rent-equipment"), List.of()),
			preset("rent-equipment", "장비 렌탈", "store", CardPreset.Category.FACILITY,
					resolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.MONTHLY, CardPreset.Direction.INCREASE, null),
					"초기 도입 부담 완화", List.of(), List.of("buy-coffee-machine"), List.of()),
			preset("interior-renovation", "인테리어 공사", "store", CardPreset.Category.FACILITY,
					resolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.TOTAL, CardPreset.Direction.INCREASE, null),
					"매장 환경 개선", List.of("launch-new-menu"), List.of("expand-store"), List.of()),
			preset("expand-store", "매장 확장 · 이전", "store", CardPreset.Category.FACILITY,
					resolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.TOTAL, CardPreset.Direction.INCREASE, null),
					"영업 공간 확대", List.of("hire-staff"), List.of("interior-renovation"), List.of()),
			preset("maintenance", "리모델링 · 유지보수", "store", CardPreset.Category.FACILITY,
					unresolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"설비 고장 위험 완화", List.of(), List.of(),
					List.of("일회 수리비와 정기 유지비의 입력 의미가 합의되지 않았습니다.")),

			preset("run-ads", "광고비 집행", "megaphone", CardPreset.Category.MARKETING,
					unresolved(CardPreset.EffectMeaning.UNRESOLVED, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"신규 고객 유입 가능성", List.of("hire-staff", "join-delivery-app"), List.of(),
					List.of("회차 광고비와 월 반복비 중 어떤 의미인지 합의되지 않았습니다.")),
			preset("join-delivery-app", "배달앱 입점", "megaphone", CardPreset.Category.MARKETING,
					unresolved(CardPreset.EffectMeaning.UNRESOLVED, CardPreset.ValueUnit.UNRESOLVED,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.NONE),
					"판매 채널 확대 가능성", List.of("run-ads"), List.of(),
					List.of("매출 증가, 판매량 비율, 수수료를 서로 다른 효과로 확정해야 합니다.")),
			preset("launch-new-menu", "신메뉴 출시", "megaphone", CardPreset.Category.MARKETING,
					unresolved(CardPreset.EffectMeaning.UNRESOLVED, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"상품 구성 다양화", List.of("run-ads", "raise-price"), List.of(),
					List.of("초기 준비비와 반복비의 입력 의미가 합의되지 않았습니다.")),
			preset("raise-price", "가격 인상", "megaphone", CardPreset.Category.MARKETING,
					unresolved(CardPreset.EffectMeaning.UNRESOLVED, CardPreset.ValueUnit.UNRESOLVED,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"판매 단가 조정 영향", List.of("launch-new-menu"), List.of(),
					List.of("가격 원인, 대상, 입력 단위가 합의되지 않았습니다.")),
			preset("membership-coupon", "멤버십 · 쿠폰", "megaphone", CardPreset.Category.MARKETING,
					unresolved(CardPreset.EffectMeaning.UNRESOLVED, CardPreset.ValueUnit.UNRESOLVED,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.DECREASE),
					"재방문 유도 가능성", List.of("launch-new-menu"), List.of("raise-price"),
					List.of("할인 비용과 가격 감소의 대상 및 기준이 합의되지 않았습니다.")),

			preset("repay-loan", "대출 상환", "money", CardPreset.Category.FINANCE,
					resolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.TOTAL, CardPreset.Direction.INCREASE, null),
					"이자 부담 완화", List.of(), List.of("take-loan"), List.of()),
			preset("take-loan", "추가 대출", "money", CardPreset.Category.FINANCE,
					resolved(CardPreset.EffectMeaning.ONE_TIME_INCOME, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.TOTAL, CardPreset.Direction.INCREASE, null),
					"운영 자금 확보", List.of("buy-coffee-machine"), List.of("repay-loan"), List.of()),
			preset("renegotiate-rent", "임대료 재계약", "money", CardPreset.Category.FINANCE,
					resolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.MONTHLY, CardPreset.Direction.DECREASE, null),
					"임대료 부담 완화", List.of(), List.of("expand-store"), List.of()),
			preset("tidy-insurance-tax", "보험 · 세금 정리", "money", CardPreset.Category.FINANCE,
					unresolved(CardPreset.EffectMeaning.RECURRING_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.DECREASE),
					"보험·세금 부담 정리", List.of(), List.of(),
					List.of("대상 비용의 증감과 주기를 확인해야 합니다.")),

			preset("change-supplier", "원재료 거래처 변경", "box", CardPreset.Category.OPERATION,
					unresolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"원가 구조 개선 가능성", List.of("bulk-purchase"), List.of(),
					List.of("직접 전환 비용과 원가 변화의 입력 의미를 구분해야 합니다.")),
			preset("bulk-purchase", "대량 선구매", "box", CardPreset.Category.OPERATION,
					resolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.PER_EXECUTION, CardPreset.Direction.INCREASE, null),
					"매입 단가 개선 가능성", List.of("change-supplier", "improve-inventory"), List.of(), List.of()),
			preset("improve-inventory", "재고 관리 개선", "box", CardPreset.Category.OPERATION,
					unresolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"폐기 위험 완화", List.of("bulk-purchase"), List.of(),
					List.of("도입 비용과 반복 사용료의 입력 의미가 합의되지 않았습니다.")),

			preset("material-price-rise", "원재료비 상승", "megaphone", CardPreset.Category.EXTERNAL,
					unresolved(CardPreset.EffectMeaning.UNRESOLVED, CardPreset.ValueUnit.UNRESOLVED,
							CardPreset.AmountMeaning.UNRESOLVED, CardPreset.Direction.INCREASE),
					"원재료비 부담 확대", List.of("raise-price", "change-supplier"), List.of(),
					List.of("대상 원가와 금액 또는 비율의 의미를 확인해야 합니다.")),
			preset("settlement-delay", "정산 지연", "box", CardPreset.Category.EXTERNAL,
					definition("direct", CardPreset.EffectRole.DIRECT,
							CardPreset.EffectMeaning.SETTLEMENT_DELAY, CardPreset.ValueUnit.DAY,
							CardPreset.AmountMeaning.PER_EXECUTION, CardPreset.Direction.NONE,
							null, true, false),
					"정산 입금 지연", List.of(), List.of(),
					List.of("지연 대상 정산과 시간 의미를 확인해야 합니다.")),
			preset("revenue-drop", "매출 급감", "megaphone", CardPreset.Category.EXTERNAL,
					resolved(CardPreset.EffectMeaning.REVENUE_RATE_CHANGE, CardPreset.ValueUnit.RATE,
							CardPreset.AmountMeaning.MONTHLY, CardPreset.Direction.DECREASE,
							CardPreset.RateBasis.BASELINE_REVENUE),
					"매출 감소 위험", List.of(), List.of(), List.of()),
			preset("sudden-expense", "돌발 지출", "bolt", CardPreset.Category.EXTERNAL,
					resolved(CardPreset.EffectMeaning.ONE_TIME_EXPENSE, CardPreset.ValueUnit.KRW,
							CardPreset.AmountMeaning.TOTAL, CardPreset.Direction.INCREASE, null),
					"예상하지 못한 비용 발생", List.of("maintenance"), List.of(), List.of()));

	private static final Map<String, CardPreset> BY_ID = PRESETS.stream()
			.collect(Collectors.toUnmodifiableMap(CardPreset::presetId, Function.identity()));

	public List<CardPreset> all() {
		return PRESETS;
	}

	@Override
	public Optional<CardPreset> find(String presetId) {
		return Optional.ofNullable(BY_ID.get(presetId));
	}

	private static CardPreset preset(String id, String title, String icon, CardPreset.Category category,
			CardPreset.InputDefinition direct, String guidance, List<String> related,
			List<String> conflicts, List<String> reviewReasons) {
		List<String> limitations = reviewReasons.isEmpty()
				? List.of("프리셋 표시 안내이며 사용자 확인 전 계산 결과로 사용할 수 없습니다.")
				: reviewReasons;
		return new CardPreset(
				id, title, icon, category,
				category == CardPreset.Category.EXTERNAL ? CardPreset.Kind.SHOCK : CardPreset.Kind.DECISION,
				direct, COMMON_EFFECTS, SCHEDULE, related, conflicts,
				new CardPreset.Guidance(guidance, CardPreset.GuidanceProvenance.PRESET, limitations),
				reviewReasons);
	}

	private static CardPreset.InputDefinition resolved(CardPreset.EffectMeaning effectMeaning,
			CardPreset.ValueUnit unit, CardPreset.AmountMeaning amountMeaning,
			CardPreset.Direction direction, CardPreset.RateBasis rateBasis) {
		return definition("direct", CardPreset.EffectRole.DIRECT, effectMeaning, unit,
				amountMeaning, direction, rateBasis, true, true);
	}

	private static CardPreset.InputDefinition unresolved(CardPreset.EffectMeaning effectMeaning,
			CardPreset.ValueUnit unit, CardPreset.AmountMeaning amountMeaning,
			CardPreset.Direction direction) {
		return definition("direct", CardPreset.EffectRole.DIRECT, effectMeaning, unit,
				amountMeaning, direction, null, true, false);
	}

	private static CardPreset.InputDefinition definition(String inputId, CardPreset.EffectRole role,
			CardPreset.EffectMeaning effectMeaning, CardPreset.ValueUnit unit,
			CardPreset.AmountMeaning amountMeaning, CardPreset.Direction direction,
			CardPreset.RateBasis rateBasis, boolean required, boolean mappingResolved) {
		return new CardPreset.InputDefinition(
				inputId, role, effectMeaning, unit, amountMeaning, direction, rateBasis,
				required, mappingResolved);
	}
}
