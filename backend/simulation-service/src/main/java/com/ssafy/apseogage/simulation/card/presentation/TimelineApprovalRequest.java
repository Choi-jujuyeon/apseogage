package com.ssafy.apseogage.simulation.card.presentation;

import com.ssafy.apseogage.simulation.card.application.CardStorageService.TimelineMove;
import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * CARD-07 요청 본문 (docs/api-spec/endpoints/card.md [CARD-07]).
 *
 * <p>계약의 {@code YYYY-MM} 문자열을 {@link YearMonth} 로 바꾸는 것까지가 이 계층의 일이다 —
 * 형식이 틀리면 저장 계층에 닿기 전에 {@code 400} 이다. 중복·회차 겹침 같은 <b>의미</b> 검증은
 * {@code CardStorageService} 가 한다(422).
 *
 * @param source CARD-06 후보의 기준 버전. {@code twinVersion} 만 대조한다 —
 *     {@code engineVersion}·{@code policyVersion} 은 비교 대상(CARD-06 후보)이 BE-033 이라 아직 없다.
 */
public record TimelineApprovalRequest(
		@NotNull Long expectedScenarioVersion,
		@Valid Source source,
		@Valid OperatingPolicyPayload operatingPolicy,
		@NotNull @Valid List<MovePayload> moves) {

	public record Source(Long scenarioVersion, Long twinVersion, String engineVersion, String policyVersion) {}

	public record MovePayload(
			@NotBlank String cardId,
			@NotBlank String scheduleMode,
			List<String> executionMonths,
			List<String> allowedMonths,
			@NotNull Integer runDurationMonths) {

		TimelineMove toDomain() {
			return new TimelineMove(cardId, scheduleMode,
					months(executionMonths), months(allowedMonths), runDurationMonths);
		}
	}

	public record OperatingPolicyPayload(
			@NotBlank String profileType,
			BigDecimal reserveRatio,
			@NotBlank String basis,
			@NotBlank String targetMetric,
			@NotBlank String policyVersion) {

		OperatingPolicy toDomain() {
			OperatingPolicy.ProfileType type;
			try {
				type = OperatingPolicy.ProfileType.valueOf(profileType);
			} catch (IllegalArgumentException unknown) {
				throw new BusinessException(ErrorCode.VALIDATION_ERROR);
			}
			// basis/targetMetric/policyVersion 위반은 canonical 생성자가 IllegalArgumentException 으로
			// 던지고 GlobalExceptionHandler 가 400 으로 옮긴다 (REVIEW HIGH-1).
			return new OperatingPolicy(type, reserveRatio, basis, targetMetric, policyVersion);
		}
	}

	public Long expectedTwinVersion() {
		return source == null ? null : source.twinVersion();
	}

	public OperatingPolicy operatingPolicyOrNull() {
		return operatingPolicy == null ? null : operatingPolicy.toDomain();
	}

	public List<TimelineMove> moveCommands() {
		return moves.stream().map(MovePayload::toDomain).toList();
	}

	private static List<YearMonth> months(List<String> raw) {
		if (raw == null) {
			return List.of();
		}
		return raw.stream().map(TimelineApprovalRequest::month).toList();
	}

	private static YearMonth month(String value) {
		try {
			return YearMonth.parse(value);
		} catch (DateTimeParseException | NullPointerException malformed) {
			throw new BusinessException(ErrorCode.VALIDATION_ERROR);
		}
	}
}
