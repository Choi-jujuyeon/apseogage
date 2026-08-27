package com.ssafy.apseogage.edge.common.api;

import java.util.List;

/**
 * 목록 응답 공통 형식.
 * MVP 데이터 규모(3~6개월 거래)에서는 offset 방식으로 충분하다.
 */
public record PageResponse<T>(
		List<T> content,
		int page,
		int size,
		long totalElements,
		boolean hasNext) {

	public static <T> PageResponse<T> of(List<T> content, int page, int size, long totalElements) {
		boolean hasNext = (long) (page + 1) * size < totalElements;
		return new PageResponse<>(content, page, size, totalElements, hasNext);
	}
}
