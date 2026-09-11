/**
 * 카드 라이브러리(FE-012)의 FE 내부 모델. HTTP DTO 가 아니다.
 *
 * 화면(`pages/ui/simulation.tsx` 의 `SimPick`)이 갖고 있던 인라인 금액 편집과 사용자 정의 카드
 * 분류 로직을 정식 레이어로 옮긴 것이다. 화면은 이 slice 의 순수 함수를 호출만 한다.
 * 근거: docs/specs/2026-09-08-card-library-fe012.md §핵심 설계 2·4, §2026-09-10 설계 개정 ②.
 */
import type { CardCategoryCode, EffectType } from '@/entities/scenario-card'

/**
 * 사용자 정의 카드의 분류 제안 — 카테고리와 일회/반복. CARD-10 `classification`(제안, 미승인)
 * 또는 로컬 규칙에서 온다. **값(금액·비율·기간)은 절대 담지 않는다** (FR-SCN-014).
 */
export interface CardClassification {
  category: CardCategoryCode | null
  effectType: EffectType
  limitations: readonly string[]
}

/**
 * 분류 요청 어댑터. `null` 은 AI 실패·후보 없음(`UNAVAILABLE`) 이며 흐름을 막지 않는다 (FR-AI-013).
 * 취소는 `AbortError` 로 거부한다 — 호출자가 늦은 응답과 구분한다.
 */
export type CardClassifier = (input: {
  title: string
  signal: AbortSignal
}) => Promise<CardClassification | null>
