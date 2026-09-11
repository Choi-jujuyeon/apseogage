# 카드 라이브러리 FE-012

담당: 박상은 · [Jira S15P21A308-302](https://ssafy.atlassian.net/browse/S15P21A308-302) · [구현 Spec](../../../../docs/specs/2026-09-08-card-library-fe012.md)

화면은 `pages/ui/simulation.tsx` 의 `SimPick` 이 계속 맡는다 (화면 계약). 이 slice 는 그 화면이 갖고
있던 **로직**을 정식 레이어로 옮긴 것이며 마크업·배치·디자인을 갖지 않는다.

## 파일 역할

- `amountEdit.ts`: 인라인 금액 편집의 순수 상태 기계. 만원 문자열 → 정수 원, 빈 값 `null`, 취소·확정 직후 blur 재저장 금지.
- `classification.ts`: 사용자 정의 카드 분류(카테고리·일회/반복)의 순수 상태 기계. `requestId` 로 늦은 응답을 버리고, AI 가 없으면 로컬 규칙으로 초안을 만든다.
- `api.ts`: CARD-10 어댑터 자리. `classification` 필드는 **2026-09-10 제안, 미승인**이다.
- `model.ts`: FE 내부 모델. HTTP DTO 가 아니다.

카드 프리셋·결제 조건 규칙은 `entities/scenario-card`, 초안 상태는 `features/scenario-draft` 의 `CardDraft` 다.

## 실제 API 연동 시

1. `CARD-10` 의 `classification` 제안이 승인되면 `createCard10Classifier` 를 인증·사업장 맥락에서 주입한다. 그 전에는 `unavailableClassifier` 로 로컬 규칙 경로만 탄다.
2. 분류 제안은 **초안**이다. 사용자가 카드 목록에서 바꿀 수 있어야 하고, 값(금액·비율·기간)은 사용자 입력이다 (FR-SCN-014). 자연어 카드 생성이 아니다.
3. 늦은 응답은 `resolveClassification` 이 `requestId` 로 버린다. 요청 취소는 `AbortSignal` 로 한다.
