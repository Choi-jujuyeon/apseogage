package com.ssafy.apseogage.gateway.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.apseogage.gateway.common.error.BusinessException;
import com.ssafy.apseogage.gateway.common.error.ErrorCode;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class RestAuthServiceClientTest {

	@Test
	void sendsOnlyTheExpectedInternalContextHeaders() throws Exception {
		AtomicReference<String> method = new AtomicReference<>();
		AtomicReference<String> path = new AtomicReference<>();
		AtomicReference<String> idempotencyKey = new AtomicReference<>();
		AtomicReference<String> requestId = new AtomicReference<>();
		AtomicReference<String> caller = new AtomicReference<>();
		AtomicReference<String> accept = new AtomicReference<>();
		AtomicReference<String> requestBody = new AtomicReference<>();
		HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
		server.createContext("/internal/auth/signup", exchange -> {
			method.set(exchange.getRequestMethod());
			path.set(exchange.getRequestURI().getPath());
			idempotencyKey.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
			requestId.set(exchange.getRequestHeaders().getFirst("X-Request-Id"));
			caller.set(exchange.getRequestHeaders().getFirst("X-Internal-Caller"));
			accept.set(exchange.getRequestHeaders().getFirst("Accept"));
			requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] response = "{\"accessToken\":\"token\"}".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(201, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		server.start();
		try {
			UUID key = UUID.fromString("4e2b8c1a-7f3d-4b21-9c8e-1a2b3c4d5e6f");
			String body = "{\"email\":\"owner@example.com\"}";
			RestAuthServiceClient client = new RestAuthServiceClient(
					"http://localhost:" + server.getAddress().getPort());

			var response = client.signup(key, "request-123", body);

			assertThat(response.status()).isEqualTo(HttpStatus.CREATED);
			assertThat(response.body()).contains("accessToken");
			assertThat(method.get()).isEqualTo("POST");
			assertThat(path.get()).isEqualTo("/internal/auth/signup");
			assertThat(idempotencyKey.get()).isEqualTo(key.toString());
			assertThat(requestId.get()).isEqualTo("request-123");
			assertThat(caller.get()).isEqualTo("gateway");
			assertThat(accept.get()).isEqualTo("application/json");
			assertThat(requestBody.get()).isEqualTo(body);
		} finally {
			server.stop(0);
		}
	}

	@Test
	void mapsTransportFailureToServiceUnavailable() throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
		int unavailablePort = server.getAddress().getPort();
		server.stop(0);
		RestAuthServiceClient client = new RestAuthServiceClient(
				"http://localhost:" + unavailablePort);

		assertThatThrownBy(() -> client.signup(
					UUID.randomUUID(), "request-123", "{}"))
				.isInstanceOf(BusinessException.class)
				.extracting(error -> ((BusinessException) error).errorCode())
				.isEqualTo(ErrorCode.SERVICE_UNAVAILABLE);
	}
}
