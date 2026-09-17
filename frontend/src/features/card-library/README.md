# 카드 라이브러리 FE-012

담당: 박상은 · [Jira S15P21A308-302](https://ssafy.atlassian.net/browse/S15P21A308-302) · [구현 Spec](../../../../docs/specs/2026-09-08-card-library-fe012.md)

화면은 `pages/ui/simulation.tsx` 의 `SimPick` 이 계속 맡는다 (화면 계약). 이 slice 는 그 화면이 갖고
있던 **로직**을 정식 레이어로 옮긴 것이며 마크업·배치·디자인을 갖지 않는다.

## 파일 역할

- `amountEdit.ts`: 인라인 금액 편집의 순수 상태 기계. 만원 문자열 → 정수 원, 빈 값 `null`, 취소·확정 직후 blur 재저장 금지.
- `classification.ts`: 사용자 정의 카드 분류(카테고리·일회/반복)의 순수 상태 기계. `requestId` 로 늦은 응답을 버리고, AI 가 없으면 로컬 규칙으로 초안을 만든다.
- `recommendation.ts`: CARD-10 `suggestions` 의 순수 상태 기계. 요청 컨텍스트가 **카드·효과·`twinVersion`** 셋이라 `classification.ts`(제목만 봄)와 다르다. 고른 추천을 **값·기간이 빈** 효과 폼 초안으로 바꾼다.
- `api.ts`: CARD-10 어댑터. `createCard10Recommender` 는 계약이 승인한 `suggestions` 를 읽고, `createCard10Classifier` 가 읽는 `classification` 필드는 **2026-09-10 제안, 미승인이며 서버가 구현하지 않았다**.
- `model.ts`: FE 내부 모델. HTTP DTO 가 아니다.

카드 프리셋·결제 조건 규칙은 `entities/scenario-card`, 초안 상태는 `features/scenario-draft` 의 `CardDraft` 다.

## 실제 API 연동 시

1. `CARD-10` 의 `classification` 제안이 승인되면 `createCard10Classifier` 를 인증·사업장 맥락에서 주입한다. 그 전에는 `unavailableClassifier` 로 로컬 규칙 경로만 탄다.
2. 분류 제안은 **초안**이다. 사용자가 카드 목록에서 바꿀 수 있어야 하고, 값(금액·비율·기간)은 사용자 입력이다 (FR-SCN-014). 자연어 카드 생성이 아니다.
3. 늦은 응답은 `resolveClassification`·`resolveRecommendation` 이 `requestId` 로 버린다. 요청 취소는 `AbortSignal` 로 한다.
4. `suggestions` 경로는 `classification` 승인과 무관하게 쓸 수 있다 — 계약이 이미 승인한 필드다. `createCard10Recommender` 를 인증·사업장 맥락에서 주입하면 되고, 주입 전에는 `unavailableRecommender` 로 직접 입력 경로만 탄다.
5. `UNAVAILABLE` 은 두 가지다. `UNAVAILABLE_AI` 는 매장 기준은 확인됐고 AI 만 실패한 것이라 "잠시 후 다시" 이고, `UNAVAILABLE_BASIS` 는 기준 자체를 확인하지 못한 것이라 "매장 연결을 확인하세요" 다. 화면이 둘을 같게 다루면 사용자가 무엇을 해야 할지 알 수 없다.
6. 추천을 고르는 것만으로 `confirmedByUser` 가 되지 않는다 (CARD-10 §4). `draftFromSuggestion` 이 `false` 로 둔다.

## 화면 연결 (2026-09-17)

`pages/ui/CardRecommendationPanel.tsx`를 `SimPick` 상세에 연결했다. 마크업은 pages에,
입력 검증·퍼센트 변환은 `recommendationDraft.ts`에 둔다. 추천을 고르면 값·기간이 빈 폼이
열리고, 사용자 확인 후 `pickState.recommendationDrafts`에 로컬 초안을 보관한다.
실제 API 문맥은 `SimPick.recommendationContext`에 `{businessId, storeId, twinVersion}`으로
주입한다. 카드·매장·버전·직접 효과가 바뀌면 이전 요청과 미확정 폼을 폐기한다.
확인된 효과 초안도 사업장·매장·Twin 버전별로 분리한다.

CARD-02/03 저장과 Simulation 입력 변환은 남아 있다. 문맥이 없으면 가짜 ID나 버전을
만들지 않고 비가용 안내를 표시한다. 개별 비용 분모는 대상 선택이 없으므로 확인을 막고
운영비 기준을 사용자가 명시적으로 선택하게 한다.

## 실제 문맥 주입과 두 번째 사용처 (2026-09-17 · FE-011 MR 4)

앱 셸(`app/prototype/PrototypeV7App.tsx`)이 `useTwin()` 에서 `{businessId, storeId, twinVersion}`
을 조립해 `SimPick` 과 `SimPlace` 에 넘긴다. **분모와 같은 Twin 버전**이다 — 추천 근거 시점이
화면의 기본 예상과 어긋나면 출처 표시가 다른 시점을 가리킨다 (BR-042). 셋 중 하나라도 없으면
`null` 이고, 빈 ID 로 `/businesses//stores//…` 를 부르지 않는다.

요청 구동부는 `useRecommendation.ts` 다. `CardRecommendationPanel` 안에 있던 절차(이전 요청
취소 → `requestId` 발급 → `begin` → `await` → `resolve`)를 나비효과 모달이 두 번째로 쓰게 되면서
한 곳으로 옮겼다. `invalidateRecommendation`(`STALE`)의 첫 프로덕션 사용처도 이 훅이다 —
패널은 remount key 로 폐기하던 자리이며 그 전략은 그대로 뒀다.
