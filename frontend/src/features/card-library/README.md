# 카드 라이브러리 FE-012

담당: 박상은 · [Jira S15P21A308-302](https://ssafy.atlassian.net/browse/S15P21A308-302) · [구현 Spec](../../../../docs/specs/2026-09-08-card-library-fe012.md)

화면은 `pages/ui/simulation.tsx` 의 `SimPick` 이 계속 맡는다 (화면 계약). 이 slice 는 그 화면이 갖고
있던 **로직**을 정식 레이어로 옮긴 것이다. 공개 프리셋 상세는 기존 상세 영역의 구획과 크기를
그대로 사용하는 `PublicPresetDetails`로 표시한다.

## 파일 역할

- `amountEdit.ts`: 인라인 금액 편집의 순수 상태 기계. 만원 문자열 → 정수 원, 빈 값 `null`, 취소·확정 직후 blur 재저장 금지.
- `classification.ts`: 사용자 정의 카드 분류(카테고리·일회/반복)의 순수 상태 기계. `requestId` 로 늦은 응답을 버리고, AI 가 없으면 로컬 규칙으로 초안을 만든다.
- `api.ts`: CARD-10 어댑터 자리. `classification` 필드는 **2026-09-10 제안, 미승인**이다.
- `model.ts`: FE 내부 모델. HTTP DTO 가 아니다.
- `publicCatalog.ts`: CARD-01 공개 DTO·페이지 검증·로그인 사용자별 조회. nullable/미합의 Schema를
  기존 FE 프리셋 타입으로 축소하지 않는다. 공유 `apiFetch`의 `/api/v1/card-presets`만 호출한다.
- `PublicPresetDetails.tsx`: 서버의 입력 기준·단위·범위·회차 기간만 표시한다. 서버가 주지 않는
  예시 금액·AI 근거·나비효과·업종 카드를 보충하지 않는다.

카드 프리셋·결제 조건 규칙은 `entities/scenario-card`, 초안 상태는 `features/scenario-draft` 의 `CardDraft` 다.

## 실제 API 연동 시

1. `CARD-10` 의 `classification` 제안이 승인되면 `createCard10Classifier` 를 인증·사업장 맥락에서 주입한다. 그 전에는 `unavailableClassifier` 로 로컬 규칙 경로만 탄다.
2. 분류 제안은 **초안**이다. 사용자가 카드 목록에서 바꿀 수 있어야 하고, 값(금액·비율·기간)은 사용자 입력이다 (FR-SCN-014). 자연어 카드 생성이 아니다.
3. 늦은 응답은 `resolveClassification` 이 `requestId` 로 버린다. 요청 취소는 `AbortSignal` 로 한다.

## 2026-09-16 공개 CARD-01 연결

- 로그인한 SimPick은 서버 목록·필터·검색·빈 상태·오류/재시도를 사용한다. 페이지를 모두 받은
  결과만 표시하며 실패를 예시 목록으로 대체하지 않는다. 사용자 변경은 요청 취소·이전 응답
  폐기·선택/입력 초기화로 처리한다. 실제 목록을 보던 세션 종료는 예시 전환 없이 로그인
  안내를 표시한다. `presetId`가 다르면 같은 이름도 별도 카드다.
- 예시 초안의 `picked`·`SIM_MONEY`·나비효과는 실제 목록에 반입하지 않는다. Schema 의미와
  KRW 범위가 확인된 카드의 금액만 기존 인라인 입력에서 편집하며, 입력·선택은 이 화면에만
  보관하는 미저장 상태다. `TOTAL`·`MONTHLY`·`PER_EXECUTION`은 각각 총액·매월·회차당으로 표시한다.
- SCN-01/02/03 공개 경로가 없어 서버 초안 생성/복원을 할 수 없다. 실제 저장/계산 단계는
  비활성 이유를 표시한다. 익명 화면은 명시적으로 예시라고 표시하고 기존 프로토타입 흐름을 유지한다.
- CARD-01의 업종 필터/`industries`는 미승인 제안이다. 현재 서버가 반환하는 공통 26개만 사용한다.
  계약 상태는 REVIEW 그대로다. 화면 연결은 실제 서비스 HTTP 검증 완료를 뜻하지 않는다.

## CARD-09의 구체적인 선행 공백

CARD-09 자체는 공개 구현됐고 scenarioId/Twin 없이 호출할 수 있다. 다만 기존 화면에서 다음
요청 입력을 실제 사용자 확정값으로 얻을 수 없어 이 연결에서는 호출하지 않는다.

1. `SimWhen`은 `SIM_MONTHS = ['9월', …, '8월']`와 0~11 인덱스만 갖는다. 사용자가 확정한
   연도가 없고 실제 전망의 시작 연월도 없다. CARD-01의 `monthFormat=YYYY-MM`은 형식일 뿐
   시작 연월이 아니다. AI-14는 Twin 버전·asOf를 주며 전망 시작월을 주지 않는다. AI-15의
   `month`는 과거 진단 대상월이라 새 계획의 시작월로 바꿀 근거가 없다. SCN 상세/공개 Twin의
   실제 계획 기준 또는 사용자가 확인한 연월 입력이 필요하다. 현재 날짜의 연도를 덧붙이지 않는다.
2. 기존 SimWhen은 빈 초안에 `starts:[2 + k % 6], len:1`을 자동 생성한다. SimPlace의
   `ripConfig`는 예시 효과율·기간과 `on:true`를 자동 채운다. 금액도 기존 예시 모드에서
   `SIM_MONEY`로 시작한다. 이름 키 기반 `CardDraft`에는 effect별 확정 여부·분모·기간 기준이
   없으므로 그 값을 CARD-09의 사용자 입력으로 간주할 수 없다.
3. 읽은 공개 Schema 중 `UNRESOLVED` 의미와 허용 범위를 가정해 채우지 않는다. 완전한
   사용자 확정 효과·실행/허용 연월을 가진 편집 입력이 생기면 CARD-09를 기존 모달 요약 위치에
   연결할 수 있다. AI 응답이나 예시 그래프에서 요청값을 역으로 만들지 않는다.

추가 입력 화면이나 연도 선택 폼은 이번 범위에서 만들지 않았다. CARD-05/10, 새 SCN backend,
private service 호출도 추가하지 않았다.
