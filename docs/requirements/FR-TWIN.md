# FR-TWIN — Financial Twin·기본 예상

> ID 접두사: `FR-TWIN` · 요구사항 수: 22 · 기준 버전: v1.5

이 문서는 Financial Twin·기본 예상 영역의 기능 요구사항 정본이다. 공통 관리 규칙은 [Requirements 안내](README.md)를 따른다.

<!-- GENERATED_RELATED_WORK_ITEMS_START -->
## 관련 구현 업무

아래 업무를 선택하면 통합 요구사항 정의서의 상세 동작·예외·완료 기준으로 이동한다.

<details>
<summary>관련 구현 업무 20건 보기</summary>

| 업무 ID | 업무명 | 담당자 | 우선순위 | 연결 요구사항 |
| --- | --- | --- | --- | --- |
| [AI-001](../요구사항%20정의서.md#work-ai-001) | 반복 거래·고정비·일회성 지출 후보 탐지 구현 | 박상은 | Highest | FR-TWIN-021 |
| [BE-002](../요구사항%20정의서.md#work-be-002) | 3종 인증·비밀번호 재설정·복수 사업장 API 구현 | 최주연 | Highest | FR-TWIN-016 |
| [BE-012](../요구사항%20정의서.md#work-be-012) | 반복·일회성 확인·분류 규칙·미분류 보존 API 구현 | 박상은 | Highest | FR-TWIN-021 |
| [BE-018](../요구사항%20정의서.md#work-be-018) | Financial Twin 현금·부채·구성요소 조회 구현 | 김민서 | Highest | FR-TWIN-001, FR-TWIN-002, FR-TWIN-003, FR-TWIN-004, FR-TWIN-005, FR-TWIN-006, FR-TWIN-007, FR-TWIN-008, FR-TWIN-009, FR-TWIN-010, FR-TWIN-011, FR-TWIN-012, FR-TWIN-017, FR-TWIN-018, FR-TWIN-019, FR-TWIN-022 |
| [BE-019](../요구사항%20정의서.md#work-be-019) | Financial Twin 버전·기준 시점·Snapshot 관리 구현 | 김민서 | High | FR-TWIN-001, FR-TWIN-002, FR-TWIN-003, FR-TWIN-004, FR-TWIN-005, FR-TWIN-006, FR-TWIN-007, FR-TWIN-008, FR-TWIN-009, FR-TWIN-010, FR-TWIN-011, FR-TWIN-012 |
| [BE-020](../요구사항%20정의서.md#work-be-020) | 기본 예상·최초 분석·진단 Snapshot·신뢰도 관리 구현 | 김민서 | Highest | FR-TWIN-001, FR-TWIN-002, FR-TWIN-003, FR-TWIN-004, FR-TWIN-005, FR-TWIN-006, FR-TWIN-007, FR-TWIN-008, FR-TWIN-009, FR-TWIN-010, FR-TWIN-011, FR-TWIN-012, FR-TWIN-013, FR-TWIN-017, FR-TWIN-022 |
| [BE-021](../요구사항%20정의서.md#work-be-021) | 30일 일 단위 현금흐름 계산 엔진 구현 | 최태선 | High | FR-TWIN-001, FR-TWIN-002, FR-TWIN-003, FR-TWIN-004, FR-TWIN-005, FR-TWIN-006, FR-TWIN-007, FR-TWIN-008, FR-TWIN-009, FR-TWIN-010, FR-TWIN-011, FR-TWIN-012, FR-TWIN-020 |
| [BE-022](../요구사항%20정의서.md#work-be-022) | 기준월 포함 향후 12개월 월 단위 시뮬레이션 구현 | 최태선 | Highest | FR-TWIN-001, FR-TWIN-002, FR-TWIN-003, FR-TWIN-004, FR-TWIN-005, FR-TWIN-006, FR-TWIN-007, FR-TWIN-008, FR-TWIN-009, FR-TWIN-010, FR-TWIN-011, FR-TWIN-012, FR-TWIN-013 |
| [BE-023](../요구사항%20정의서.md#work-be-023) | SimulationRun·Result 버전·화면 일관성 구현 | 최태선 | Highest | FR-TWIN-014 |
| [BE-024](../요구사항%20정의서.md#work-be-024) | 진단·Dashboard·운영 목표 핵심 지표 계산 구현 | 최태선 | Highest | FR-TWIN-014, FR-TWIN-018, FR-TWIN-019, FR-TWIN-020 |
| [BE-025](../요구사항%20정의서.md#work-be-025) | 기본 예상·계획 1개 비교와 원인 기여도 계산 구현 | 최태선 | Highest | FR-TWIN-013, FR-TWIN-014 |
| [BE-040](../요구사항%20정의서.md#work-be-040) | 복수 사업장 권한·개인정보 마스킹·감사 보안 하드닝 | 최주연 | Highest | FR-TWIN-016 |
| [BE-041](../요구사항%20정의서.md#work-be-041) | ACTIVE 전용 자동 재평가·Dashboard 변화 반영 구현 | 최태선 | High | FR-TWIN-015, FR-TWIN-021 |
| [BE-045](../요구사항%20정의서.md#work-be-045) | 알림 읽음·중복 억제·기본 임계값 API 구현 | 박재명 | High | FR-TWIN-015 |
| [FE-002](../요구사항%20정의서.md#work-fe-002) | 반응형 앱 셸·사업장 선택·맥락형 이동 구조 구현 | 최주연 | High | FR-TWIN-016 |
| [FE-008](../요구사항%20정의서.md#work-fe-008) | 한 화면 대시보드·실제 12개월·적용 결과 전망 구현 | 박재명 | Highest | FR-TWIN-001, FR-TWIN-002, FR-TWIN-003, FR-TWIN-004, FR-TWIN-005, FR-TWIN-006, FR-TWIN-007, FR-TWIN-008, FR-TWIN-009, FR-TWIN-010, FR-TWIN-011, FR-TWIN-012, FR-TWIN-013, FR-TWIN-014, FR-TWIN-015, FR-TWIN-016, FR-TWIN-017, FR-TWIN-018, FR-TWIN-019, FR-TWIN-020, FR-TWIN-022 |
| [FE-019](../요구사항%20정의서.md#work-fe-019) | 이상 변화 근거·정상 처리·계획 반영·재평가 진입 구현 | 박재명 | High | FR-TWIN-015, FR-TWIN-021 |
| [FE-020](../요구사항%20정의서.md#work-fe-020) | Initial Sync·Simulation·SAVED 재평가 Job 상태 UI 구현 | 박재명 | High | FR-TWIN-017 |
| [QA-003](../요구사항%20정의서.md#work-qa-003) | Simulation 골든 데이터·KPI·화면 일관성 검증 | 최태선 | High | FR-TWIN-013, FR-TWIN-014, FR-TWIN-019 |
| [QA-005](../요구사항%20정의서.md#work-qa-005) | v1.3 핵심 E2E·5단계 사용성·브라우저 호환 검증 | 박재명 | High | FR-TWIN-015, FR-TWIN-016 |

</details>
<!-- GENERATED_RELATED_WORK_ITEMS_END -->

| ID | 요구사항 | 인수 조건 | 우선순위 |
| --- | --- | --- | --- |
| FR-TWIN-001 | 확인 거래·반복 패턴·예정 정산·예정 지출로 Financial Twin을 생성해야 한다. | 사용자 확인 후 기본 예상을 실행할 수 있다. | Highest |
| FR-TWIN-002 | Twin은 현재 현금·부채·반복 수입/지출·예정 수입/지출·정산 패턴·장기 가정을 포함해야 한다. | 현금과 부채가 분리되고 각 값의 출처를 조회할 수 있다. | Highest |
| FR-TWIN-003 | Twin 생성 기준 시점과 버전을 관리해야 한다. | SimulationRun에서 사용 버전을 식별한다. | Highest |
| FR-TWIN-004 | 신규 데이터나 사용자 수정 반영 시 새 버전을 생성해야 한다. | 과거 Simulation 입력이 보존된다. | Highest |
| FR-TWIN-005 | 카드를 적용하지 않고 현재 운영·확정 일정·승인 기초 가정을 유지하는 기본 예상을 생성해야 한다. | 사용자 화면에는 기본 예상으로 표시하고 동일 기준 시점·초기 잔액·Twin 버전으로 계획과 비교하며 이미 편입된 변경을 중복 적용하지 않는다. | Highest |
| FR-TWIN-006 | 향후 30일을 일 단위로 계산해야 한다. | 일별 시작 잔액·수입·지출·종료 잔액을 확인한다. | Highest |
| FR-TWIN-007 | 기준월을 포함한 향후 12개월의 월별 결과를 제공해야 한다. | 2026-09 기준이면 2026-09~2027-08의 12칸이다. 30일 뒤에 12개월을 붙이지 않고 기준월의 실제 누적과 잔여 예상을 중복 없이 결합한다. | Highest |
| FR-TWIN-008 | 자료가 부족한 구간은 신뢰 수준·부족 항목·근사 가정·검증 한계를 표시해야 한다. | 3개월 미만 자료나 미확인 원가를 확정값으로 표현하지 않는다. 모르는 원가율을 0으로 채우거나 검증되지 않은 범위를 확률로 표시하지 않는다. | Highest |
| FR-TWIN-009 | 사용자는 장기 매출·비용 가정과 비용 항목의 연동 기준·적용 범위·효력 기간을 확인·수정할 수 있어야 한다. | 시스템 추정과 사용자 승인값을 구분하고 판매량 연동·매출 비율·고정 금액의 근거를 새 버전에 반영한다. v6 지출 나비효과의 월별 운영비/항목별 분모와 제외 구성·버전을 제공하며 은행 출금 총액으로 대체하지 않는다. | Highest |
| FR-TWIN-010 | 시뮬레이션 Dashboard는 현재 현금·이번 달 순현금흐름·향후 3개월 누적 순현금·예상 최저 잔액·이번 달 예상 유입/유출·현재 적용 결과 상태를 표시해야 한다. | 모든 전망 지표가 선택 사업장에 현재 적용된 하나의 SimulationResult에서 파생된다. | Highest |
| FR-TWIN-011 | 실제·예정·추정·사용자 가정을 시각적으로 구분해야 한다. | 색상 외 텍스트·아이콘으로도 출처가 구분된다. | Highest |
| FR-TWIN-012 | 기본 예상은 최근 매출 수준·영업일·완만한 추세와 근거 있는 계절성을 반영하고 비용은 성격별로 전망해야 한다. | 전년도 복사 대신 단순 기준 방법과 비교 검증한다. 12개월 이력만으로 연간 계절성을 검증했다고 표시하지 않으며 확정 고정비·일회성 지출·정산 일정을 구분한다. | Highest |
| FR-TWIN-013 | 시뮬레이션 Dashboard의 핵심 차트는 버튼으로 전환 가능한 `비교 보기`와 `전망 보기`를 제공해야 한다. 비교 보기는 직전 12개월 실제 순현금흐름과 현재 적용 결과의 향후 12개월 순현금흐름을 같은 12개월 축에 두 개의 선으로 겹쳐 표시하고, 전망 보기는 향후 12개월 적용 결과만 막대그래프로 표시한다. | 두 보기는 같은 현재 적용 SimulationResult를 사용한다. 과거와 미래를 24개월 연속 시간축으로 연결하지 않으며 월별 0원 기준선·양수와 음수·최저 월을 구분한다. | Highest |
| FR-TWIN-014 | Dashboard의 KPI·차트·예상 유입/유출·최저 월은 동일한 기준월·SimulationResult 버전을 사용해야 한다. | 월별 합계·월말 잔액 기반 지표는 차트 배열과 원 단위까지 일치한다. 월중 최저 잔액·Cash Gap 등 위험 KPI는 같은 결과의 원래 계산 해상도로 검증하며 월말 잔액으로 대체하지 않는다. | Highest |
| FR-TWIN-015 | 내 가게 진단은 이상 변화 목록을 제공해야 한다. | 중요·보통·참고 수준과 발생 시각을 표시하고 관련 상세로 이동할 수 있다. | Highest |
| FR-TWIN-016 | 사업장 전환 시 이전 사업장의 계산 결과를 섞어 표시하지 않아야 한다. | 선택 사업장 ID와 각 Dashboard 데이터의 businessId가 모두 일치한다. | Highest |
| FR-TWIN-017 | Initial Sync 완료 후 최근 12개월 기준의 최초 분석 보고서를 생성해야 한다. | 분석 기간·거래 수·반복 패턴 수·월평균 유입·유출·순현금흐름·비용 구성·미분류 건수를 표시한다. | Highest |
| FR-TWIN-018 | 내 가게 진단의 요약은 이번 달 실제 유입·유출·순현금흐름과 오늘의 현금성 계좌 잔액을 구분해 표시해야 한다. | 실제 확정값과 전망값이 섞이지 않고 같은 기준 시각을 사용한다. | Highest |
| FR-TWIN-019 | 내 가게 진단은 현재 현금에서 남은 고정비와 세금 준비금을 제외한 `지금 사용 가능한 현금`을 계산해 구성 내역과 함께 표시해야 한다. | 현재 현금·차감 항목·기준 기간·각 값의 출처를 확인할 수 있고 부채 잔액은 현금에서 임의 상계하지 않는다. | Highest |
| FR-TWIN-020 | 내 가게 진단은 향후 30일의 예상 잔액과 주요 예정 유입·유출을 날짜 순서로 제공해야 한다. | 예정 정산 지연과 고정비 지급일을 반영하고 최소 유지 잔액 선 및 최초 위반일을 표시한다. | Highest |
| FR-TWIN-021 | 이상 변화는 근거 거래·평소 범위·현금 영향·지속성 여부를 제공하고 사용자가 `정상으로 처리`하거나 계획 카드에 반영할 수 있어야 한다. | 정상 처리 이력은 보존되고 계획 반영 시 출처가 연결된 카드 초안이 생성되며 사용자 확인 전 Simulation에 적용되지 않는다. | Highest |
| FR-TWIN-022 | 내 가게 진단은 직전 12개월의 월별 유입·유출·순현금흐름과 비용 구성을 조회할 수 있어야 한다. | 월을 선택하면 해당 월의 거래와 집계 근거를 확인할 수 있다. | High |
