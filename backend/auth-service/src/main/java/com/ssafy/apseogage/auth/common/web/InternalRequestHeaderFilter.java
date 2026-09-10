package com.ssafy.apseogage.auth.common.web;

import com.ssafy.apseogage.auth.common.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Auth Internal REST의 필수 호출 헤더를 fail-closed로 검사한다 (공통규약 §13). */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class InternalRequestHeaderFilter extends OncePerRequestFilter {

	public static final String CALLER_HEADER = "X-Internal-Caller";
	private static final String GATEWAY = "gateway";
	private static final String INTERNAL_PREFIX = "/internal";

	private final Clock clock;

	public InternalRequestHeaderFilter(Clock clock) {
		this.clock = clock;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		// Spring MVC가 matrix parameter나 인코딩을 해석해 Controller에 연결하더라도
		// 원본 문자열 차이로 보호가 빠지지 않도록 Auth 일부가 아닌 /internal 전체를 잠근다.
		return !path.startsWith(INTERNAL_PREFIX);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain chain) throws ServletException, IOException {
		String suppliedRequestId = request.getHeader(RequestIdFilter.HEADER);
		String caller = request.getHeader(CALLER_HEADER);
		if (!RequestIdFilter.isValid(suppliedRequestId) || !GATEWAY.equals(caller)) {
			writeUnauthorized(request, response);
			return;
		}
		chain.doFilter(request, response);
	}

	private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response)
			throws IOException {
		ErrorCode code = ErrorCode.UNAUTHORIZED;
		Object requestIdAttribute = request.getAttribute(RequestIdFilter.ATTRIBUTE);
		String requestId = requestIdAttribute == null ? "unknown" : requestIdAttribute.toString();

		response.setStatus(code.status().value());
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.getWriter().write("""
				{"timestamp":"%s","status":%d,"code":"%s","message":"%s","details":[],"requestId":"%s"}
				""".formatted(
				clock.instant(), code.status().value(), code.name(), code.message(), requestId).trim());
	}
}
