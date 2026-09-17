package com.ssafy.apseogage.simulation.ai.chat.application;

import com.ssafy.apseogage.simulation.ai.chat.domain.ChatAnswer;
import com.ssafy.apseogage.simulation.ai.chat.domain.ChatIntent;
import com.ssafy.apseogage.simulation.ai.chat.domain.ChatQuestion;
import com.ssafy.apseogage.simulation.ai.chat.domain.ConversationalContext;
import com.ssafy.apseogage.simulation.ai.chat.domain.QueryCapability;
import com.ssafy.apseogage.simulation.ai.summary.application.SafetyPolicyGuard;
import com.ssafy.apseogage.simulation.ai.summary.domain.GeneratedSummary;
import com.ssafy.apseogage.simulation.ai.toolgateway.domain.AiRequestContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 인사와 능력 안내에 답한다 ({@code S15P21A308-453}).
 *
 * <p><b>무엇을 말할지와 어떻게 말할지를 나눈다.</b> 내용은 {@link CapabilityPhrases}
 * 가 정하고 — 그 답은 서버가 알고 모델이 지어내면 안 된다 — 모델은 그것을 사람 말로
 * 옮기기만 한다.
 *
 * <p><b>세 겹으로 막는다.</b>
 *
 * <ol>
 *   <li>{@link ConversationalAnswerGuard} — 숫자·날짜·판단이 있으면 폐기
 *   <li>{@link SafetyPolicyGuard} — 데이터 답변과 같은 금융 안전정책
 *   <li>템플릿 폴백 — 위 둘에 걸리거나 LLM 이 죽어도 답은 나간다
 * </ol>
 *
 * <p>세 번째가 중요하다. 인사에 실패하는 챗봇은 고장 난 것으로 보인다.
 */
@Service
public class ConversationalAnswerComposer {

	private static final Logger log =
			LoggerFactory.getLogger(ConversationalAnswerComposer.class);

	private final CapabilityResolver capabilityResolver;
	private final ConversationalNarrator narrator;
	private final ConversationalAnswerGuard guard;
	private final SafetyPolicyGuard safetyGuard;

	public ConversationalAnswerComposer(
			CapabilityResolver capabilityResolver,
			Optional<ConversationalNarrator> narrator,
			ConversationalAnswerGuard guard,
			SafetyPolicyGuard safetyGuard) {

		// Optional 로 받는다. AI Service 주소가 없으면 빈이 없고, 그때도 템플릿으로 답한다.
		this.capabilityResolver = capabilityResolver;
		this.narrator = narrator.orElse(null);
		this.guard = guard;
		this.safetyGuard = safetyGuard;
	}

	/**
	 * 답한다. <b>실패하지 않는다</b> — 최악의 경우 템플릿이다.
	 *
	 * @param intent {@code SMALL_TALK} 또는 {@code CAPABILITY}
	 */
	public ChatAnswer compose(
			AiRequestContext context, ChatQuestion question, ChatIntent intent) {

		List<QueryCapability> capabilities = capabilityResolver.describe(
				context.hasScenario(), question.allowExternalSources(), null, null);

		List<String> answerable = CapabilityPhrases.answerable(capabilities);
		List<String> unavailable = CapabilityPhrases.unavailable(capabilities);
		List<String> suggested = SuggestedQuestions.of(capabilities);

		ConversationalContext safe = new ConversationalContext(
				question.content(), intent, answerable, unavailable, suggested);

		GeneratedSummary draft = generate(safe);
		if (draft == null) {
			return template(safe, context);
		}

		return ChatAnswer.conversational(
				text(draft), context.basis(),
				// 후속 질문은 서버가 만든 것으로 고정한다. 모델이 지어낸 질문은
				// 조회할 수 없는 것일 수 있다.
				suggested);
	}

	/** 초안을 만든다. 쓸 수 없으면 {@code null} — 호출자가 템플릿으로 간다. */
	private GeneratedSummary generate(ConversationalContext safe) {
		if (narrator == null) {
			return null;
		}
		GeneratedSummary draft;
		try {
			draft = narrator.narrate(safe);
		} catch (AnswerNarrator.NarrationException e) {
			log.info("대화 문장 생성 실패. 템플릿으로 답한다. cause={}",
					e.getClass().getSimpleName());
			return null;
		}

		if (draft == null || draft.isBlank()) {
			return null;
		}
		if (!guard.passes(draft)) {
			// 값은 남기지 않는다 (NFR-034). 걸렸다는 사실만 남긴다.
			log.info("대화 답변에 숫자·날짜·판단이 섞였다. 템플릿으로 답한다. purpose={}",
					safe.purpose());
			return null;
		}
		SafetyPolicyGuard.Verdict safety = safetyGuard.inspect(draft.allSentences());
		if (!safety.passed()) {
			log.warn("대화 답변 안전정책 위반. 템플릿으로 답한다. reasons={}", safety.reasons());
			return null;
		}
		return draft;
	}

	/** 문장을 한 덩어리로 합친다. 계약의 {@code answer} 는 문자열 하나다. */
	private static String text(GeneratedSummary draft) {
		List<String> parts = new ArrayList<>();
		if (draft.headline() != null && !draft.headline().isBlank()) {
			parts.add(draft.headline().trim());
		}
		for (String line : draft.body()) {
			if (line != null && !line.isBlank()) {
				parts.add(line.trim());
			}
		}
		return String.join(" ", parts);
	}

	/**
	 * LLM 없이 만드는 답.
	 *
	 * <p>재료는 같다 — {@link CapabilityPhrases} 다. 문장이 덜 자연스러울 뿐 내용은
	 * 정확하고, 무엇보다 <b>실패하지 않는다</b>.
	 */
	private static ChatAnswer template(ConversationalContext safe, AiRequestContext context) {
		StringBuilder sb = new StringBuilder();
		if (safe.intent() == ChatIntent.SMALL_TALK) {
			sb.append("안녕하세요, 사장님. 무엇을 도와드릴까요? ");
		}

		if (safe.nothingAnswerable()) {
			sb.append("아직 답변에 쓸 수 있는 자료가 없어요. 데이터 연결이 끝나면 알려 드릴게요.");
		} else {
			sb.append("이런 것을 물어보실 수 있어요 — ");
			sb.append(String.join(", ", safe.answerable())).append('.');
			if (!safe.unavailable().isEmpty()) {
				sb.append(" 지금 쓸 수 없는 것도 있어요: ");
				sb.append(String.join(", ", safe.unavailable())).append('.');
			}
		}

		return ChatAnswer.conversational(sb.toString(), context.basis(), safe.suggested());
	}
}
