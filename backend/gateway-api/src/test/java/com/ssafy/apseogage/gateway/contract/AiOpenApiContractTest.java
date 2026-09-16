package com.ssafy.apseogage.gateway.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.apseogage.gateway.RedisTestSupport;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** AI 공개 경로가 프런트에 자유 형식 맵 대신 실제 wire 계약을 제공하는지 검증한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(RedisTestSupport.class)
class AiOpenApiContractTest {

	private static final String BASE =
			"/api/v1/businesses/{businessId}/stores/{storeId}";

	@Autowired
	private MockMvc mvc;

	private JsonNode spec;

	@BeforeEach
	void loadSpec() throws Exception {
		String body = mvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		spec = new ObjectMapper().readTree(body);
	}

	@Test
	void questionRequestAndResponsePublishTypedFields() {
		JsonNode operation = operation("/ai/questions", "post");
		JsonNode request = resolve(operation.path("requestBody").path("content")
				.path("application/json").path("schema"));
		assertThat(request.path("properties").toString())
				.contains("content", "scenarioId", "allowExternalSources", "expectedBasis", "history");
		assertThat(request.path("required").toString()).contains("content", "expectedBasis");
		assertThat(resolve(request.path("properties").path("expectedBasis"))
				.path("required").toString()).contains("twinVersion");

		JsonNode response = response("/ai/questions", "post");
		assertThat(response.path("properties").toString())
				.contains("answer", "answerStatus", "metrics", "sources", "basis", "warnings");
		assertThat(response.path("additionalProperties").asBoolean(true)).isFalse();
		assertThat(response.toString()).doesNotContain("isArray", "isBigDecimal", "missingNode");
	}

	@Test
	void contextExplanationAndDiagnosticsPublishTheirPublicShapes() {
		assertProperties(response("/ai/context", "get"),
				"retention", "basis", "capabilities", "suggestedQuestions");
		assertProperties(response("/simulation-results/{resultId}/explanation", "get"),
				"resultId", "explanationStatus", "why", "verification");
		assertProperties(response("/diagnostics/summary", "get"),
				"month", "summaryStatus", "metrics", "coverage", "verification");
	}

	private JsonNode operation(String path, String method) {
		return spec.path("paths").path(BASE + path).path(method);
	}

	private JsonNode response(String path, String method) {
		return resolve(operation(path, method).path("responses").path("200")
				.path("content").path("application/json").path("schema"));
	}

	private void assertProperties(JsonNode schema, String... names) {
		assertThat(schema.path("additionalProperties").asBoolean(true)).isFalse();
		assertThat(schema.path("properties").toString()).contains(names);
		assertThat(schema.toString()).doesNotContain("isArray", "isBigDecimal", "missingNode");
	}

	private JsonNode resolve(JsonNode schema) {
		return schema.has("$ref")
				? spec.at(schema.path("$ref").asText().substring(1))
				: schema;
	}
}
