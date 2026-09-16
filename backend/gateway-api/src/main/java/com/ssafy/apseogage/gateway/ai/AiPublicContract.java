package com.ssafy.apseogage.gateway.ai;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * AI 공개 경로의 OpenAPI 전용 계약.
 *
 * <p>이 타입들은 런타임 응답 변환에 사용하지 않는다. Gateway 는 하류의 {@code JsonNode}를
 * 그대로 전달하고, 이 클래스는 프런트 타입 생성기가 공개 필드와 중첩 구조를 알 수 있게만 한다.
 */
public final class AiPublicContract {

	private AiPublicContract() {
	}

	@Schema(types = {"null"}, name = "AiNull")
	public static final class NullValue {
		private NullValue() {
		}
	}

	public enum Retention { SESSION_ONLY }
	public enum SummaryStatus { VERIFIED, DISCARDED, UNAVAILABLE }
	public enum MetricUnit { KRW, PERCENT, COUNT, DAYS }
	public enum Role { USER, ASSISTANT }
	public enum SourceType { STORE, PLAN, EXTERNAL }
	public enum CapabilityStatus { AVAILABLE, DEGRADED, UNAVAILABLE, DISABLED_BY_USER }

	@Schema(name = "AiChatQuestionRequest", requiredProperties = {"content", "expectedBasis"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatQuestionRequest(
			@Schema(maxLength = 1000) String content,
			@Schema(types = {"string", "null"}) String scenarioId,
			Boolean allowExternalSources,
			ChatQuestionBasis expectedBasis,
			@ArraySchema(maxItems = 10) List<ChatTurn> history) {
	}

	@Schema(name = "AiChatQuestionBasis", requiredProperties = {"twinVersion"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatQuestionBasis(
			@Schema(minimum = "1") Long twinVersion,
			@Schema(types = {"integer", "null"}, format = "int64", minimum = "1")
			Long scenarioVersion) {
	}

	@Schema(name = "AiChatTurn", requiredProperties = {"role", "content"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatTurn(Role role, String content) {
	}

	@Schema(name = "AiQueryContextResponse",
			requiredProperties = {"retention", "retentionNotice", "scenario", "basis",
					"capabilities", "suggestedQuestions", "externalSourcesAvailable"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record QueryContextResponse(
			Retention retention,
			String retentionNotice,
			@Schema(implementation = Object.class, anyOf = {QueryScenario.class, NullValue.class})
			QueryScenario scenario,
			QueryBasis basis,
			List<QueryCapability> capabilities,
			List<String> suggestedQuestions,
			boolean externalSourcesAvailable) {
	}

	@Schema(name = "AiQueryScenario", requiredProperties = {"scenarioId", "name"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record QueryScenario(String scenarioId, String name) {
	}

	@Schema(name = "AiQueryBasis",
			requiredProperties = {"twinVersion", "scenarioVersion", "asOf", "stale"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record QueryBasis(
			long twinVersion,
			@Schema(types = {"integer", "null"}, format = "int64") Long scenarioVersion,
			OffsetDateTime asOf,
			boolean stale) {
	}

	@Schema(name = "AiQueryCapability",
			requiredProperties = {"code", "sourceType", "status", "reasonCode", "asOf"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record QueryCapability(
			String code,
			SourceType sourceType,
			CapabilityStatus status,
			@Schema(types = {"string", "null"}) String reasonCode,
			@Schema(types = {"string", "null"}, format = "date-time") OffsetDateTime asOf) {
	}

	@Schema(name = "AiChatAnswerResponse",
			requiredProperties = {"answer", "answerStatus", "metrics", "sources", "basis",
					"warnings", "limitations", "followUpQuestions", "notice", "elapsedMs"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatAnswerResponse(
			@Schema(types = {"string", "null"}) String answer,
			SummaryStatus answerStatus,
			List<ChatMetric> metrics,
			List<ChatSource> sources,
			ChatAnswerBasis basis,
			List<ChatWarning> warnings,
			List<String> limitations,
			List<String> followUpQuestions,
			@Schema(types = {"string", "null"}) String notice,
			long elapsedMs) {
	}

	@Schema(name = "AiChatMetric",
			requiredProperties = {"code", "label", "value", "unit", "period", "sourceIds"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatMetric(
			String code,
			String label,
			BigDecimal value,
			MetricUnit unit,
			MetricPeriod period,
			List<String> sourceIds) {
	}

	@Schema(name = "AiMetricPeriod", requiredProperties = {"from", "to"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record MetricPeriod(LocalDate from, LocalDate to) {
	}

	@Schema(name = "AiChatSource",
			requiredProperties = {"sourceId", "type", "label", "reference"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatSource(
			String sourceId,
			SourceType type,
			String label,
			ChatReference reference) {
	}

	@Schema(name = "AiChatReference",
			requiredProperties = {"resourceType", "referenceId", "version"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatReference(
			String resourceType,
			String referenceId,
			@Schema(types = {"integer", "null"}, format = "int64") Long version) {
	}

	@Schema(name = "AiChatAnswerBasis", requiredProperties = {"twinVersion", "scenarioVersion"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatAnswerBasis(
			long twinVersion,
			@Schema(types = {"integer", "null"}, format = "int64") Long scenarioVersion) {
	}

	@Schema(name = "AiChatWarning", requiredProperties = {"code", "capabilityCode", "retryable"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ChatWarning(
			String code,
			@Schema(types = {"string", "null"}) String capabilityCode,
			boolean retryable) {
	}

	@Schema(name = "AiResultExplanationResponse",
			requiredProperties = {"resultId", "explanationStatus", "when", "howMuch", "why",
					"whatIf", "basis", "verification", "limitations", "notice"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ResultExplanationResponse(
			String resultId,
			SummaryStatus explanationStatus,
			@Schema(types = {"string", "null"}) String when,
			@Schema(types = {"string", "null"}) String howMuch,
			List<ExplanationCause> why,
			@Schema(types = {"string", "null"}) String whatIf,
			ExplanationBasis basis,
			Verification verification,
			List<String> limitations,
			@Schema(types = {"string", "null"}) String notice) {
	}

	@Schema(name = "AiExplanationCause",
			requiredProperties = {"cardId", "label", "impactAmount", "share"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ExplanationCause(
			@Schema(types = {"string", "null"}) String cardId,
			String label,
			long impactAmount,
			BigDecimal share) {
	}

	@Schema(name = "AiExplanationBasis",
			requiredProperties = {"twinVersion", "scenarioVersion", "engineVersion", "dataSyncedAt",
					"assumptions"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record ExplanationBasis(
			long twinVersion,
			@Schema(types = {"integer", "null"}, format = "int64") Long scenarioVersion,
			String engineVersion,
			OffsetDateTime dataSyncedAt,
			List<String> assumptions) {
	}

	@Schema(name = "AiVerification", requiredProperties = {"checkedFigures", "mismatchCount"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record Verification(int checkedFigures, int mismatchCount) {
	}

	@Schema(name = "AiDiagnosticsSummaryResponse",
			requiredProperties = {"month", "summaryStatus", "headline", "body", "metrics", "basis",
					"coverage", "limitations", "notice", "verification"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record DiagnosticsSummaryResponse(
			String month,
			SummaryStatus summaryStatus,
			@Schema(types = {"string", "null"}) String headline,
			@Schema(types = {"array", "null"}) List<String> body,
			List<DiagnosticsMetric> metrics,
			DiagnosticsBasis basis,
			DiagnosticsCoverage coverage,
			List<String> limitations,
			@Schema(types = {"string", "null"}) String notice,
			Verification verification) {
	}

	@Schema(name = "AiDiagnosticsMetric",
			requiredProperties = {"code", "label", "value", "unit", "period"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record DiagnosticsMetric(
			String code,
			String label,
			BigDecimal value,
			MetricUnit unit,
			MetricPeriod period) {
	}

	@Schema(name = "AiDiagnosticsBasis",
			requiredProperties = {"twinVersion", "asOf", "sourceSyncedAt", "stale"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record DiagnosticsBasis(
			long twinVersion,
			OffsetDateTime asOf,
			OffsetDateTime sourceSyncedAt,
			boolean stale) {
	}

	@Schema(name = "AiDiagnosticsCoverage",
			requiredProperties = {"unclassifiedTransactionCount", "unmatchedSettlementCount"},
			additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
	public record DiagnosticsCoverage(
			int unclassifiedTransactionCount,
			int unmatchedSettlementCount) {
	}
}
