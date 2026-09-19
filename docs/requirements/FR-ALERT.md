# FR-ALERT — 지속 추적·알림

> ID 접두사: `FR-ALERT` · 요구사항 수: 11 · 기준 버전: v1.5

이 문서는 지속 추적·알림 영역의 기능 요구사항 정본이다. 공통 관리 규칙은 [Requirements 안내](README.md)를 따른다.

<!-- GENERATED_RELATED_WORK_ITEMS_START -->
## 관련 구현 업무

아래 업무를 선택하면 통합 요구사항 정의서의 상세 동작·예외·완료 기준으로 이동한다.

<details>
<summary>관련 구현 업무 6건 보기</summary>

| 업무 ID | 업무명 | 담당자 | 우선순위 | 연결 요구사항 |
| --- | --- | --- | --- | --- |
| [BE-041](../요구사항%20정의서.md#work-be-041) | ACTIVE 전용 자동 재평가·Dashboard 변화 반영 구현 | 최태선 | High | FR-ALERT-001, FR-ALERT-002 |
| [BE-045](../요구사항%20정의서.md#work-be-045) | 알림 읽음·중복 억제·기본 임계값 API 구현 | 박재명 | High | FR-ALERT-001, FR-ALERT-002, FR-ALERT-003, FR-ALERT-004, FR-ALERT-005, FR-ALERT-006, FR-ALERT-007, FR-ALERT-008, FR-ALERT-009, FR-ALERT-010, FR-ALERT-011 |
| [FE-008](../요구사항%20정의서.md#work-fe-008) | 한 화면 대시보드·실제 12개월·적용 결과 전망 구현 | 박재명 | Highest | FR-ALERT-011 |
| [FE-019](../요구사항%20정의서.md#work-fe-019) | 이상 변화 근거·정상 처리·계획 반영·재평가 진입 구현 | 박재명 | High | FR-ALERT-001, FR-ALERT-002, FR-ALERT-003, FR-ALERT-004, FR-ALERT-005, FR-ALERT-006, FR-ALERT-007, FR-ALERT-008, FR-ALERT-009, FR-ALERT-011 |
| [FE-022](../요구사항%20정의서.md#work-fe-022) | 마이페이지 복수 사업장·데이터 소스·알림 동의 관리 구현 | 최주연 | High | FR-ALERT-001, FR-ALERT-002, FR-ALERT-003, FR-ALERT-004, FR-ALERT-005, FR-ALERT-006, FR-ALERT-007, FR-ALERT-008, FR-ALERT-009 |
| [QA-005](../요구사항%20정의서.md#work-qa-005) | v1.3 핵심 E2E·5단계 사용성·브라우저 호환 검증 | 박재명 | High | FR-ALERT-010, FR-ALERT-011 |

</details>
<!-- GENERATED_RELATED_WORK_ITEMS_END -->

| ID | 요구사항 | 인수 조건 | 우선순위 |
| --- | --- | --- | --- |
| FR-ALERT-001 | 신규 실제 데이터 반영 후 ACTIVE 시나리오를 자동 재평가해야 한다. | 같은 데이터 버전으로 중복 재평가하지 않는다. | Highest |
| FR-ALERT-002 | 판정·Cash Gap·최소 유지 잔액·최저 잔액 또는 기본 임계값을 넘은 유의미한 변화에 인앱 알림을 생성해야 한다. | 변화 전후 값·원인·적용 임계값을 포함한다. | Highest |
| FR-ALERT-003 | 큰 지출·매출 감소·재료비 비중 상승·정산 금액 불일치·정산 지연·고정비 변화·예측 경로 이탈을 기본 알림 유형으로 지원해야 한다. | 승인 탐지 정책의 표본·기간·원천 근거와 단위를 확인한다. | Highest |
| FR-ALERT-004 | 알림은 심각도·생성 시각·읽음 상태·연결 대상·중복 키를 가져야 한다. | 읽음 처리 후 상태가 유지된다. | Highest |
| FR-ALERT-005 | 같은 원인과 데이터 버전의 중복 알림을 억제하고 기본 24시간 Cooldown을 적용해야 한다. | 동일 이벤트로 하루 동안 알림이 반복 생성되지 않으며 운영 설정 변경 이력을 확인할 수 있다. | Highest |
| FR-ALERT-006 | 알림에서 관련 재평가 결과·시나리오·이상 거래로 이동할 수 있어야 한다. | 연결 대상이 없으면 안전하게 안내한다. | Highest |
| FR-ALERT-007 | 사용자는 활성 시나리오 자동 재평가와 인앱 알림 동의를 변경할 수 있어야 한다. | 철회 후 새 알림을 생성하지 않는다. | Highest |
| FR-ALERT-008 | 사용자별 임계값·쿨다운을 편집할 수 있어야 한다. | 변경값이 이후 탐지부터 적용된다. | Medium |
| FR-ALERT-009 | 모바일 Push를 발송할 수 있어야 한다. | 동의한 사용자에게만 발송한다. | Medium |
| FR-ALERT-010 | 기본 변화 감지 임계값을 운영 설정으로 관리해야 한다. | 초기값은 매출 -15%, 재료비 비중 +3%p, 정산 지연 +1일, 고정비 +5%, 활성 계획 잔여 현금 -30%이며 변경 이력을 남긴다. | Highest |
| FR-ALERT-011 | Dashboard 변화 목록은 전체 또는 중요 항목으로 필터링할 수 있어야 한다. | 중요도·발생 시각·읽음 여부가 선택 사업장 기준으로 유지된다. | Highest |

## 2026-09-15 · S15P21A308-411 / S15P21A308-290 · BE-045 승인 범위

사용자 승인 A/B/C에 따라 수신 동의·목록·읽음은 사용자와 사업장별로 분리한다. 실제 재평가 판정은
`SAFE / RESERVE_BREACH / CASH_GAP`을 유지하고, 원천에 없는 근거·통계·대상 조회 가능 여부는 null 또는 빈 배열로 표현한다.
변경 전후 값과 적용한 운영 규칙을 수신 시점의 스냅샷으로 보존한다. 상세 기준은
[승인 Spec](../specs/2026-09-15-notification-internal-contract.md), [ALT 계약](../api-spec/endpoints/alt.md)을 따른다.

이번 BE-045의 재평가 수신 설정은 새 재평가 **알림**을 제어한다. Simulation의 자동 계산 실행 중단을 구현했다는 뜻이 아니다.
Financial 유형별 상세 원천은 아래 2026-09-19 승인 범위로 확장한다. 관련 대상 공개 상세 API,
사용자 임계값 편집(FR-ALERT-008), Push(FR-ALERT-009)는 개별 선행 구현/Stretch 범위로 남는다. 요구사항 전체의 완료 여부는 [검증 기록](../reviews/2026-09-15-notification-be045-verification.md)과 구분한다.


## 2026-09-19 · S15P21A308-290 · FR-ALERT-003 승인 탐지 계약

Financial은 정상 Twin 저장 트랜잭션에서 같은 사업장·매장의 확인된 자료를 읽어 탐지 기록과
`ANOMALY_DETECTED` Outbox를 함께 저장한다. LLM 판단이나 원천에 없는 수치를 사용하지 않는다.
현재 탐지 상태는 기존 `DETECTED`다. 이번 범위에서 정상 처리·계획 반영 API를 추가하지 않는다.

| 유형 | 승인 초기 기준 | 자료 경계 |
| --- | --- | --- |
| SALES_DROP | 직전 4주 동일 요일 평균 대비 -15% 이하 | KST 전일의 완료 POS, 같은 관측 채널 집합, 유효 표본 3개 이상 |
| MATERIAL_COST_RATIO_SPIKE | 직전 완료 월 대비 재료비/매출 비중 +3%p 이상 | 완료 월 2개, 매출 양수, 월 전체 수집·분류 확인 |
| SETTLEMENT_AMOUNT_MISMATCH | 기존 대사 결과 AMOUNT_MISMATCH | 기존 대사 근거 재사용, 별도 금액 대사 공식 없음 |
| SETTLEMENT_DELAY | 실제 입금예정일보다 1일 이상 경과하고 잔여액 존재 | 예정일 없는 업로드·완료 입금 제외 |
| RECURRING_COST_CHANGED | 동일 확인 반복 항목의 이전 확정 금액 대비 +5% 이상 | 이전·현재 확정 표본 2개, 신규 항목 제외 |
| LARGE_EXPENSE | 같은 분류 직전 28일 중앙값의 3배 이상이며 10만원 이상 | KST 전일 단건 실제 지출, 이전 표본 10건 이상 |
| FORECAST_DEVIATION | 실제 월 순현금흐름이 예상보다 낮고 차이가 예상 절댓값의 30% 이상 | 월 시작 전에 저장한 예상과 동일 완료 월 실제, 예상 0·불완전 수집 제외 |

예측 이탈의 예상 입력은 schema 2 동결 가정의 `approvedBaseline.readiness.monthly=true`와
해당 월의 실제 계산된 `cashIn`·`cashOut`으로 확인한다. 관측 자료의 `dataStatus.cash`는
과거 수집 완전성이므로 승인된 예상의 계산 가능 여부로 사용하지 않는다. 이 값이
`INCOMPLETE`여도 승인 가정으로 계산 가능한 예상은 비교할 수 있으며, 실제 비교 월의
계좌 전체 수집·분류 확인 조건은 별도로 모두 충족해야 한다. 가장 최근의 적격 과거 예상이
계산 불가능하면 더 오래된 예상으로 대체하지 않는다. 기존 예상·원천 품질 표시는 변경하지 않는다.

누락일을 매출 0으로 채우거나 공용 거래를 매장에 귀속하지 않는다. 예정 거래·내부 이체·분석 제외를
실제 지출 표본으로 쓰지 않는다. 자료 부족·미완료 기간에는 탐지를 보류한다. 새 정책 버전은
`anomaly-1.0`, 심각도는 `WARNING`이며 근거 없는 `CRITICAL` 승격은 없다.

Notification은 인앱 동의와 존재하는 유형 설정을 확인한다. 자동 재평가 동의는 기존
`SCENARIO_RISK_CHANGED` 알림에만 적용한다. 437 설정 API는 별도 미병합 작업이다. 해당 컬럼이 없거나
유효한 설정 객체에 해당 키가 없으면 기존 동의를 유지하고, 명시적 false 또는 잘못된 값은 수신하지 않는다.
사용자·사업장·매장·유형·scopeKey마다 게시 시점 기준 24시간 Cooldown을 적용한다. 미동의/Cooldown으로
억제한 원천도 dedup에 남겨 재동의·중복 전송으로 소급 게시하지 않는다. REPLAY는 게시하지 않는다.

변경 전후 금액과 evidence.amount는 원 단위 정수다. 비율·일수는 changes의 RATIO/DAYS로 보존한다.
화면은 원래 라벨, 비율·%p·일수·배수를 표시하고 관련 공개 상세가 없으면 안전하게 안내한다.
Financial 탐지 운영 정책과 변경 이력은 Financial 소유이며 Notification 수신 정책과 분리한다.
사용자 임계값 편집(FR-ALERT-008), Push(FR-ALERT-009), 외부 POS 직접 연동은 이번 범위에 포함하지 않는다.
