package com.ssafy.apseogage.financial.pattern.presentation;

import java.util.List;

/**
 * {@code REC-03} 요청 본문 ({@code rec.md} §1).
 *
 * @param candidateIds 대상 후보 공개 식별자. 빈 배열은 {@code 400}
 * @param status       {@code CONFIRMED} 또는 {@code EXCLUDED}. {@code MODIFIED} 는
 *                     후보마다 분류가 달라 일괄로 할 수 없다
 */
public record RecurringCandidateBulkConfirmRequest(List<String> candidateIds, String status) {
}
