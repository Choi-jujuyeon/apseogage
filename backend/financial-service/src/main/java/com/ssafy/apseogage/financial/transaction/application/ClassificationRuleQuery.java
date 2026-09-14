package com.ssafy.apseogage.financial.transaction.application;

import com.ssafy.apseogage.financial.transaction.infrastructure.ClassificationRuleStore;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 사용자 확정 분류 규칙 목록 ({@code TX-03} / {@code FIN-I09}).
 *
 * <p>{@code revertible} 과 {@code appliedCount} 를 <b>저장하지 않고 파생한다.</b> 저장하면
 * 규칙 상태·이력과 어긋날 수 있고, 어긋났을 때 무엇이 정본인지가 또 하나의 규약이 된다.
 */
@Service
public class ClassificationRuleQuery {

	public record RuleView(
			String ruleId,
			String counterpartyPattern,
			String category,
			boolean excluded,
			String excludeReason,
			long appliedCount,
			String createdBy,
			OffsetDateTime createdAt,
			boolean revertible) {
	}

	private final ClassificationRuleStore rules;

	public ClassificationRuleQuery(ClassificationRuleStore rules) {
		this.rules = rules;
	}

	@Transactional(readOnly = true)
	public Page<RuleView> list(long businessId, long storeId, int page, int size) {
		List<RuleView> content = rules.list(businessId, storeId, page, size).stream()
				.map(r -> new RuleView(
						r.publicId(),
						r.counterparty(),
						r.category(),
						r.excluded(),
						r.excludeReason(),
						rules.appliedCount(r.id()),
						// 계약의 createdBy 는 rule_type 이다. created_by_user_id 는 사람을 가리키는
						// 별 컬럼이며 이 필드가 아니다.
						r.type().name(),
						r.createdAt(),
						r.revertible()))
				.toList();

		return new PageImpl<>(content, PageRequest.of(page, size), rules.count(businessId, storeId));
	}
}
