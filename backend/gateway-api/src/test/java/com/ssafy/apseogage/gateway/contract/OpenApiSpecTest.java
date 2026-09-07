package com.ssafy.apseogage.gateway.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ssafy.apseogage.gateway.RedisTestSupport;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * OpenAPI 명세를 파일로 뽑는다 — 프론트 타입 드리프트 검사의 입력 (체크리스트 §6).
 *
 * <p>왜 테스트로 뽑는가: CI 에서 명세를 얻으려면 gateway-api 를 기동해 {@code /v3/api-docs} 를
 * 읽어야 한다. 별도 job 에서 컨테이너를 띄우고 포트를 기다리는 대신, 이미 컨텍스트를
 * 올리는 테스트 단계에서 MockMvc 로 같은 엔드포인트를 읽는다. 서버 기동·포트 대기가 없다.
 *
 * <p>산출물: {@code build/openapi.json}. CI 의 `contract` job 이 이 파일로
 * {@code openapi-typescript} 를 돌려 {@code frontend/src/api/schema.d.ts} 를 재생성하고
 * {@code git diff --exit-code} 로 비교한다. Backend 가 API 를 바꿨는데 프론트 타입을
 * 갱신하지 않으면 그 시점에 CI 가 깨진다.
 *
 * <p>이 테스트는 명세의 <b>내용</b>을 단언하지 않는다. 무엇이 옳은 명세인지는 여기서 정하지
 * 않고, "Backend 와 Frontend 가 같은 명세를 보고 있는가" 만 CI 가 판정한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(RedisTestSupport.class)
class OpenApiSpecTest {

	/** CI 의 contract job 이 읽는 경로. Gradle 테스트 작업 디렉터리는 모듈 루트다. */
	private static final Path OUTPUT = Path.of("build", "openapi.json");

	@Autowired
	private MockMvc mockMvc;

	// 애플리케이션 빈을 주입받지 않는다. 여기서 필요한 것은 파싱과 정렬뿐이고,
	// spring.jackson 설정(예: non_null 제외)이 명세 출력에 섞이면 안 된다.
	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	@DisplayName("/v3/api-docs 를 build/openapi.json 으로 뽑는다")
	void dumpOpenApiSpec() throws Exception {
		String body = mockMvc.perform(get("/v3/api-docs"))
				.andReturn()
				.getResponse()
				.getContentAsString(StandardCharsets.UTF_8);

		assertThat(body)
				.as("springdoc 이 명세를 반환해야 한다. 비어 있으면 test 프로파일에서 꺼진 것이다")
				.isNotBlank();

		ObjectNode spec = (ObjectNode) objectMapper.readTree(body);

		// servers 는 MockMvc 환경에서 http://localhost 로 채워진다. 실행 환경마다 달라지므로
		// 제거한다. 남겨두면 로컬과 CI 가 서로 다른 schema.d.ts 를 만들어 드리프트로 오판한다.
		spec.remove("servers");

		assertThat(spec.has("paths"))
				.as("명세에 paths 가 있어야 한다")
				.isTrue();

		Files.createDirectories(OUTPUT.getParent());
		Files.writeString(
				OUTPUT,
				objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(spec),
				StandardCharsets.UTF_8);

		assertThat(OUTPUT).exists();
	}
}
