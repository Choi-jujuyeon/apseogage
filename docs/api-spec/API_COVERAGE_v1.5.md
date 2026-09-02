# 프로토타입·요구사항 대비 API 커버리지 v1.5

## 결론

- 등록 API: 112건
- 구현 검토 대상: 105건(`REVIEW`)
- 신규 구현 제외: 7건(`DEPRECATED`)
- 카테고리: 23개

현재 프로토타입의 핵심 흐름은 105개 구현 검토 API로 연결할 수 있다. 다만 이 문서에서 `REVIEW`인 계약은 담당자 합의 전이며 바로 구현 기준으로 확정한 `READY` 상태가 아니다.

## v1.5에서 보완한 누락·충돌

| 영역 | 기존 문제 | 반영 결과 |
| --- | --- | --- |
| 카드 실행 시점 | `startAt/endAt` 연속 기간으로 비연속 월 선택 불가 | CARD-01·02·03·05·06·07, SCN-03·06을 `scheduleMode`, `executionMonths`, `allowedMonths` 기준으로 변경 |
| 결과 리포트 | 결과 KPI 중심으로 전년도 실제·계획·기본 예상·운영 유형 적합성·개선안 데이터 부족 | SIM-02 응답에 12개월 배열, 판정, 기여도, Engine 기반 개선안, 데이터 기준·한계 추가 |
| 시뮬레이션 히스토리 | 저장 당시 결과와 최신 재평가 결과 구분 부족 | SCN-01·03에 `savedEvaluation`, `latestReevaluation`, `stale`, 카드 타임라인 추가 |
| SAVED 재평가 | 프로토타입 문구대로 모든 저장 계획을 매일 계산하면 Job·이력·비용 증가 | ACTIVE만 자동, SAVED는 사용자 조회·요청 시 RES-04로 재평가하도록 확정 |
| Dashboard | 현재값과 차트에 필요한 실제·전망 배열 계약 부족 | DASH-01에 current, historicalMonthly, forecastMonthly, appliedResult, dataQuality 추가 |
| 자체 계정 복구 | FR-AUTH-012에 대응하는 API 없음 | AUTH-13 비밀번호 재설정 요청, AUTH-14 재설정 확정 추가 |
| AI에게 물어보기 | FR-AI-016~020에 대응하는 대화 API 없음 | AI-10 대화 생성, AI-11 질문 전송, AI-12 메시지·근거 조회 추가 |
| 제외 흐름 | 자연어 카드 생성과 한계 역산 API가 현재 UX와 충돌 | AI-01~05, SIM-04~05를 삭제하지 않고 `DEPRECATED` 처리 |

## 재평가 공수 판단

모든 SAVED 계획을 매일 자동 재평가하면 계획 수만큼 Simulation Job, 동시성 제어, 멱등성 키, 실패 재시도, 결과 이력, AI 설명 비용과 알림 중복 억제가 필요하다. 사용자당 SAVED 개수가 늘수록 공수가 선형으로 증가하고, 보지 않는 계획도 계속 계산한다.

MVP 정책은 다음과 같다.

1. 신규 확정 Twin 데이터가 반영되면 ACTIVE 계획만 자동 재평가한다.
2. SAVED 계획의 저장 당시 결과는 변경하지 않는다.
3. SAVED가 최신 Twin보다 오래되면 히스토리에 `stale`을 표시한다.
4. 사용자가 히스토리를 열거나 `최신 데이터로 다시 계산`을 선택하면 RES-04를 호출한다.
5. 같은 `scenarioId + twinVersion + engineVersion` 재평가는 기존 Job 또는 결과를 재사용한다.
6. 모든 SAVED의 일괄·일일 자동 재평가는 Medium 확장 범위로 남긴다.

## API에서 바로 확정하면 안 되는 항목

- `REVIEW`를 `READY`로 바꾸기 전 FE·BE·AI·ERD 담당자가 요청·응답 필드와 Enum을 함께 확인한다.
- `CardExecutionMonth`, `ScenarioEvaluation`, `SimulationSuggestion` 저장 구조가 ERD에 반영되기 전 구현에서 임시 JSON 필드를 확정하지 않는다.
- 개선안의 예상 숫자는 LLM이 만들지 않고 반드시 후보 SimulationResult를 참조한다.
- SCN-01 목록 조회 자체가 SAVED 재평가 Job을 생성하지 않도록 한다.

## 다음 합의 순서

1. CARD-01·02·03·05·06·07의 실행 월 계약
2. SCN-01·03과 RES-04의 히스토리·재평가 계약
3. SIM-02와 DASH-01의 월별 배열·KPI 정의
4. AUTH-13·14와 AI-10~12의 신규 API
5. ERD 반영 후 관련 API를 `READY`로 전환
