package com.ssafy.apseogage.gateway.recurring;

import com.ssafy.apseogage.gateway.common.error.BusinessException;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpMethod;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Financial FIN-I05~07을 호출한다. 외부가 보낸 내부 문맥 헤더는 사용하지 않는다. */
@Component
public class RestRecurringCandidateClient {
	public record Scope(long userId, long businessId, long storeId, String requestId) {}

	private final RestClient client;
	private final ObjectMapper mapper;

	public RestRecurringCandidateClient(@Value("${apseogage.financial.base-url}") String baseUrl,
			ObjectMapper mapper) {
		this.client = RestClient.builder().baseUrl(baseUrl).build();
		this.mapper = mapper;
	}

	public JsonNode list(Scope scope, String status, int page, int size) {
		String path = "/internal/stores/" + scope.storeId() + "/recurring-candidates?page=" + page + "&size=" + size
				+ (status == null ? "" : "&status=" + status);
		return exchange(scope, HttpMethod.GET, path, null, null);
	}

	public JsonNode decide(Scope scope, String candidateId, JsonNode body) {
		return exchange(scope, HttpMethod.PATCH, "/internal/stores/" + scope.storeId()
				+ "/recurring-candidates/" + segment(candidateId), null, body);
	}

	public JsonNode bulkConfirm(Scope scope, String key, JsonNode body) {
		return exchange(scope, HttpMethod.POST, "/internal/stores/" + scope.storeId()
				+ "/recurring-candidates/bulk-confirm", key, body);
	}

	private JsonNode exchange(Scope scope, HttpMethod method, String path, String key, JsonNode body) {
		try {
			var request = client.method(method).uri(path)
					.header("X-Internal-Caller", "gateway-api")
					.header("X-User-Id", Long.toString(scope.userId()))
					.header("X-Business-Id", Long.toString(scope.businessId()))
					.header("X-Store-Id", Long.toString(scope.storeId()))
					.header("X-Request-Id", scope.requestId());
			if (key != null) request.header("Idempotency-Key", key);
			if (body != null) request.body(body);
			String response = request.retrieve().body(String.class);
			if (response == null) throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
			return mapper.readTree(response);
		} catch (HttpClientErrorException e) {
			throw mapped(e);
		} catch (RestClientException e) {
			throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
		} catch (BusinessException e) {
			throw e;
		} catch (RuntimeException e) {
			throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
		}
	}

	private BusinessException mapped(HttpClientErrorException e) {
		try {
			JsonNode body = mapper.readTree(e.getResponseBodyAsString());
			ErrorCode code = ErrorCode.valueOf(body.path("code").asText());
			if (code.status().value() == e.getStatusCode().value()) return new BusinessException(code);
		} catch (RuntimeException ignored) { }
		return new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
	}

	private static String segment(String value) {
		if (value == null || !value.matches("rp_[A-Za-z0-9]+")) throw new BusinessException(ErrorCode.VALIDATION_ERROR);
		return value;
	}
}
