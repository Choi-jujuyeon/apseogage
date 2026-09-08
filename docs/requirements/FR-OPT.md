# FR-OPT — Optimization·제약 검증

> ID 접두사: `FR-OPT` · 요구사항 수: 12 · 기준 버전: v1.5

이 문서는 Optimization·제약 검증 영역의 기능 요구사항 정본이다. 공통 관리 규칙은 [Requirements 안내](README.md)를 따른다.

<!-- GENERATED_RELATED_WORK_ITEMS_START -->
## 관련 구현 업무

아래 업무를 선택하면 통합 요구사항 정의서의 상세 동작·예외·완료 기준으로 이동한다.

<details>
<summary>관련 구현 업무 7건 보기</summary>

| 업무 ID | 업무명 | 담당자 | 우선순위 | 연결 요구사항 |
| --- | --- | --- | --- | --- |
| [AI-003](../요구사항%20정의서.md#work-ai-003) | Engine 추천 실행 월·제약 미충족 사유 설명 구현 | 최태선 | Highest | FR-OPT-001, FR-OPT-002, FR-OPT-003, FR-OPT-004, FR-OPT-005, FR-OPT-006, FR-OPT-007, FR-OPT-008, FR-OPT-009, FR-OPT-010, FR-OPT-011, FR-OPT-012 |
| [BE-032](../요구사항%20정의서.md#work-be-032) | 비연속 실행 월·자동 배치 허용 월·OperatingPolicy 구현 | 최태선 | Highest | FR-OPT-001, FR-OPT-002, FR-OPT-003, FR-OPT-004, FR-OPT-005, FR-OPT-006, FR-OPT-007, FR-OPT-008, FR-OPT-009, FR-OPT-010, FR-OPT-011, FR-OPT-012 |
| [BE-033](../요구사항%20정의서.md#work-be-033) | 허용 실행 월 기반 자동 배치·Simulation 후보 평가 구현 | 최태선 | Highest | FR-OPT-001, FR-OPT-002, FR-OPT-003, FR-OPT-004, FR-OPT-005, FR-OPT-006, FR-OPT-007, FR-OPT-008, FR-OPT-009, FR-OPT-010, FR-OPT-011, FR-OPT-012 |
| [BE-034](../요구사항%20정의서.md#work-be-034) | Hard Constraint·실행 월·금융/사업 제약 Validator 구현 | 최태선 | Highest | FR-OPT-001, FR-OPT-002, FR-OPT-003, FR-OPT-004, FR-OPT-005, FR-OPT-006, FR-OPT-007, FR-OPT-008, FR-OPT-009, FR-OPT-010, FR-OPT-011, FR-OPT-012 |
| [BE-035](../요구사항%20정의서.md#work-be-035) | Preference 점수·유사 후보 제거·추천 실행안 1개 선정 구현 | 최태선 | Highest | FR-OPT-001, FR-OPT-002, FR-OPT-003, FR-OPT-004, FR-OPT-005, FR-OPT-006, FR-OPT-007, FR-OPT-008, FR-OPT-009, FR-OPT-010, FR-OPT-011, FR-OPT-012 |
| [BE-036](../요구사항%20정의서.md#work-be-036) | 제한 재탐색·무해결 상태·확장형 검색 모듈 구현 | 최태선 | Medium | FR-OPT-001, FR-OPT-002, FR-OPT-003, FR-OPT-004, FR-OPT-005, FR-OPT-006, FR-OPT-007, FR-OPT-008, FR-OPT-009, FR-OPT-010, FR-OPT-011, FR-OPT-012 |
| [FE-013](../요구사항%20정의서.md#work-fe-013) | 카드 실행 월·운영 유형 선택·5단계 진행 화면 구현 | 박상은 | High | FR-OPT-001, FR-OPT-002, FR-OPT-003, FR-OPT-004, FR-OPT-005, FR-OPT-006, FR-OPT-007, FR-OPT-008, FR-OPT-009, FR-OPT-010, FR-OPT-011, FR-OPT-012 |

</details>
<!-- GENERATED_RELATED_WORK_ITEMS_END -->

| ID | 요구사항 | 인수 조건 | 우선순위 |
| --- | --- | --- | --- |
| FR-OPT-001 | 허용된 Searchable Variable로 후보를 생성해야 한다. | 고정 변수는 후보 간 바뀌지 않는다. | Highest |
| FR-OPT-002 | MVP는 설정 상한 안에서 제한 전수조사를 우선해야 한다. | 생성·평가 후보 수를 기록한다. | Highest |
| FR-OPT-003 | 탐색공간이 상한을 넘으면 범위 축소 요청 또는 안전한 샘플링을 적용해야 한다. | 무제한 탐색이 발생하지 않는다. | Highest |
| FR-OPT-004 | 모든 후보는 Simulation Engine으로 계산해야 한다. | AI가 결과 숫자를 작성하지 않는다. | Highest |
| FR-OPT-005 | Hard Constraint 위반 후보를 제거해야 한다. | 잠근 조건 위반 후보가 노출되지 않는다. | Highest |
| FR-OPT-006 | 부채·날짜·현금 부족·명시적 최소 현금 Hard Constraint를 검사하고 희망 보유 목표와 구분해야 한다. | 하드 제약 위반 후보는 제거한다. 매출 비율/사업장 희망 잔액 목표만 미달한 후보는 미달 월·금액을 표시해 추천할 수 있다. | Highest |
| FR-OPT-007 | 운영 유형의 목표로 유효 후보의 순위를 결정해야 한다. | 지키기형은 월말 보유 목표 미달 합계·미달 월 수·현금 여유 순, 최고 매출형은 12개월 계획 매출·운영손익·현금 여유 순으로 평가한다. 대출 유입·잔액 합계를 매출로 최적화하지 않는다. | Highest |
| FR-OPT-008 | 동일 입력 기준으로 지키기형·최고 매출형의 추천 배치를 비교하고 사용자가 한 안을 선택할 수 있어야 한다. | 동일 배치는 중복 안내한다. 입력 금액·효과 가정·고정 월은 자동 변경하지 않으며 실제 평가 후보 수와 탐색 한계를 표시한다. 선택한 안만 승인 저장한다. | Highest |
| FR-OPT-009 | 유효 후보가 부족하면 허용 변수로 제한 재탐색할 수 있어야 한다. | 횟수와 변경 변수를 기록한다. | Highest |
| FR-OPT-010 | Hard Constraint를 만족하는 후보가 없으면 불가능 상태와 충돌 조건을 반환해야 한다. | 희망 목표 미달만으로 NO_VALID_PLACEMENT를 반환하지 않는다. 불가능 상태에서 제약을 몰래 완화하거나 대출을 추가하지 않는다. | Highest |
| FR-OPT-011 | 신규 대출은 사용자가 허용한 경우에만 시뮬레이션 후보에 포함해야 한다. | 대출 제외 시 관련 후보가 없고, 포함 시에도 실제 대출 가능·승인 여부를 단정하지 않는다. | Highest |
| FR-OPT-012 | 고급 Solver를 교체 가능한 검색 모듈로 확장할 수 있어야 한다. | Simulation 규칙에는 영향을 주지 않는다. | Medium |
