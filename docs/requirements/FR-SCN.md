# FR-SCN — 시나리오 입력·편집

> ID 접두사: `FR-SCN` · 요구사항 수: 27 · 기준 버전: v1.5

이 문서는 시나리오 입력·편집 영역의 기능 요구사항 정본이다. 공통 관리 규칙은 [Requirements 안내](README.md)를 따른다.

<!-- GENERATED_RELATED_WORK_ITEMS_START -->
## 관련 구현 업무

아래 업무를 선택하면 통합 요구사항 정의서의 상세 동작·예외·완료 기준으로 이동한다.

<details>
<summary>관련 구현 업무 24건 보기</summary>

| 업무 ID | 업무명 | 담당자 | 우선순위 | 연결 요구사항 |
| --- | --- | --- | --- | --- |
| [AI-002](../요구사항%20정의서.md#work-ai-002) | 직접 입력 카드 복수 효과 종합 영향 요약 구현 | 박상은 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-022, FR-SCN-029 |
| [AI-009](../요구사항%20정의서.md#work-ai-009) | AI 요약·결과 설명 응답 숫자 검증·Fallback 구현 | 고대영 | High | FR-SCN-022 |
| [BE-024](../요구사항%20정의서.md#work-be-024) | 진단·Dashboard·ReservePolicy 핵심 지표 계산 구현 | 최태선 | Highest | FR-SCN-027, FR-SCN-028 |
| [BE-028](../요구사항%20정의서.md#work-be-028) | DecisionCard·CardEffect 복수 효과 Schema 구현 | 최태선 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-020 |
| [BE-029](../요구사항%20정의서.md#work-be-029) | 직접 카드 CRUD·잠금·활성 상태 구현 | 최태선 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-020 |
| [BE-030](../요구사항%20정의서.md#work-be-030) | 카드 프리셋·효과 상세·직접·범위 입력 구현 | 최태선 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-005, FR-SCN-006, FR-SCN-007, FR-SCN-008, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-021, FR-SCN-029 |
| [BE-031](../요구사항%20정의서.md#work-be-031) | 직접 카드 복수 효과·필수값 검증 API 구현 | 최태선 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-020 |
| [BE-032](../요구사항%20정의서.md#work-be-032) | 비연속 실행 월·자동 배치 허용 월·ReservePolicy 구현 | 최태선 | Highest | FR-SCN-005, FR-SCN-008, FR-SCN-018, FR-SCN-019, FR-SCN-023, FR-SCN-027, FR-SCN-028, FR-SCN-030 |
| [BE-033](../요구사항%20정의서.md#work-be-033) | 허용 실행 월 기반 자동 배치·Simulation 후보 평가 구현 | 최태선 | Highest | FR-SCN-018, FR-SCN-030 |
| [BE-034](../요구사항%20정의서.md#work-be-034) | Hard Constraint·실행 월·금융/사업 제약 Validator 구현 | 최태선 | Highest | FR-SCN-023, FR-SCN-027, FR-SCN-030 |
| [BE-037](../요구사항%20정의서.md#work-be-037) | AI 카드 요약·결과 설명·질의응답 Tool Gateway·감사 로그 구현 | 고대영 | Highest | FR-SCN-022 |
| [BE-043](../요구사항%20정의서.md#work-be-043) | 시나리오 DRAFT·SAVED·ACTIVE·ARCHIVED 생명주기 구현 | 박재명 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017 |
| [BE-044](../요구사항%20정의서.md#work-be-044) | Preview·최종 리포트·히스토리 평가 버전 분리 구현 | 최태선 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017 |
| [FE-010](../요구사항%20정의서.md#work-fe-010) | 직접 카드·복수 효과·잠금·타임라인 계획 편집기 구현 | 박상은 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-020, FR-SCN-026 |
| [FE-011](../요구사항%20정의서.md#work-fe-011) | 직접 카드 실행 월·복수 효과 확인·종합 영향 요약 화면 구현 | 박상은 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-020, FR-SCN-022 |
| [FE-012](../요구사항%20정의서.md#work-fe-012) | 간결한 카드 라이브러리·설정 모달·사용자 정의 카드 UI 구현 | 박상은 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-005, FR-SCN-006, FR-SCN-007, FR-SCN-008, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017, FR-SCN-021, FR-SCN-025, FR-SCN-029 |
| [FE-013](../요구사항%20정의서.md#work-fe-013) | 카드 실행 월·운영 유형 선택·5단계 진행 화면 구현 | FE 담당자 | High | FR-SCN-005, FR-SCN-008, FR-SCN-018, FR-SCN-019, FR-SCN-023, FR-SCN-026, FR-SCN-027, FR-SCN-030 |
| [FE-018](../요구사항%20정의서.md#work-fe-018) | 반응형·접근성·맥락형 이동·로딩/빈/오류 UX 마감 | 박재명 | High | FR-SCN-025 |
| [FE-021](../요구사항%20정의서.md#work-fe-021) | 계획 초안 1개·임시 저장·활성 선택 UX 구현 | 박재명 | Highest | FR-SCN-003, FR-SCN-004, FR-SCN-006, FR-SCN-007, FR-SCN-009, FR-SCN-010, FR-SCN-011, FR-SCN-012, FR-SCN-013, FR-SCN-014, FR-SCN-015, FR-SCN-016, FR-SCN-017 |
| [QA-003](../요구사항%20정의서.md#work-qa-003) | Simulation 골든 데이터·KPI·화면 일관성 검증 | 최태선 | High | FR-SCN-028 |
| [QA-004](../요구사항%20정의서.md#work-qa-004) | Sprint 3 비연속 실행 월·계획 결과·저장 통합 검증 | 박상은 | High | FR-SCN-020 |
| [QA-005](../요구사항%20정의서.md#work-qa-005) | v1.3 핵심 E2E·5단계 사용성·브라우저 호환 검증 | 박재명 | High | FR-SCN-026, FR-SCN-030 |
| [QA-007](../요구사항%20정의서.md#work-qa-007) | AI 카드 요약·결과 설명·근거 기반 질의응답 안전 평가 | 고대영 | High | FR-SCN-022 |
| [QA-010](../요구사항%20정의서.md#work-qa-010) | v1.5 요구사항·API·ERD 계약 정합성 검토 | 박재명 | High | FR-SCN-030 |

</details>
<!-- GENERATED_RELATED_WORK_ITEMS_END -->

| ID | 요구사항 | 인수 조건 | 우선순위 |
| --- | --- | --- | --- |
| FR-SCN-003 | 직접 편집 화면에서 고정 조건·추천 가능한 시점 범위·선호·제외 옵션을 구분해 입력할 수 있어야 한다. | 고정 조건과 추천 가능 범위가 별도 필드와 상태로 표시된다. | Highest |
| FR-SCN-004 | 카드 필수값 누락 시 폼 검증으로 누락 항목과 입력 방법을 안내해야 한다. | 필수값이 입력되지 않으면 Simulation을 실행하지 않으며 별도의 가정 선택으로 값을 대체하지 않는다. | Highest |
| FR-SCN-005 | 저장 또는 실행 전에 카드명·실행 월·효과·금액·반복 여부·잠금 상태를 요약해 보여줘야 한다. | 사용자는 한 화면에서 최종 적용 조건을 확인할 수 있다. | Highest |
| FR-SCN-006 | 사용자는 직접 구성한 카드와 효과를 수정·저장·취소할 수 있어야 한다. | 저장하지 않은 변경으로 Simulation을 실행하지 않는다. | Highest |
| FR-SCN-007 | 사용자는 `전체`를 포함한 카테고리별 카드 라이브러리 또는 사용자 정의 입력으로 카드를 직접 추가할 수 있어야 한다. | 자연어 입력이나 AI 없이 카드를 선택해 Simulation에 추가할 수 있고 데스크톱에서는 선택 목록을 한 번에 4개씩 탐색한다. | Highest |
| FR-SCN-008 | 사용자는 효과별 입력 방식을 `DIRECT` 또는 `RANGE`로 선택하고 금액·비율·카드 실행 월 기준 상대 시작 시점·지속 기간·반복주기·결제 방식을 수정할 수 있어야 한다. | 직접 입력값 또는 범위의 최솟값·최댓값과 효과 적용 규칙이 다음 실행 입력 Snapshot에 반영된다. | Highest |
| FR-SCN-009 | 카드를 삭제하거나 비활성화할 수 있어야 한다. | 비활성 카드는 계산에서 제외된다. | Highest |
| FR-SCN-010 | 일회성·반복·매출률·원가율·시점 이동·영업 중단 효과를 지원해야 한다. | 모든 프리셋이 공통 효과로 변환된다. | Highest |
| FR-SCN-011 | 직원 채용·근무시간·장비 구매·대량 발주·지급일·대출 조기상환·영업시간·가격/광고 프리셋을 제공해야 한다. | 기본 의사결정을 직접 선택할 수 있다. | Highest |
| FR-SCN-012 | 매출 감소·원재료비 상승·카드 정산 지연·배달 정산 지연·긴급 지출·임시 휴업 프리셋을 제공해야 한다. | 기본 충격을 직접 선택할 수 있다. | Highest |
| FR-SCN-013 | 사용자 정의 카드를 생성할 수 있어야 한다. | 공통 효과 중 하나 이상으로 변환 가능한 사건을 저장한다. | Highest |
| FR-SCN-014 | 불확실한 매출·비용 효과는 사용자가 단일 값 또는 범위로 직접 입력해야 한다. | `잘 모르겠어요`나 보수적·기준·낙관적 가정 선택으로 값을 자동 생성하지 않고 AI도 근거 없이 증가율을 확정하지 않는다. | Highest |
| FR-SCN-015 | MVP 편집기는 한 번에 하나의 계획 초안을 구성하고 기본 예상과 비교할 수 있어야 한다. | 다른 계획의 카드·잠금·타임라인이 현재 초안에 섞이지 않는다. | Highest |
| FR-SCN-016 | 사용자는 초안 이름을 변경·전환·임시 저장할 수 있어야 한다. | 재접속 또는 불러오기 후 내용이 유지된다. | Highest |
| FR-SCN-017 | 카드를 잠가 자동 배치와 탐색에서 변경되지 않게 해야 한다. | 잠금 해제 전까지 시점과 조건이 유지된다. | Highest |
| FR-SCN-018 | 잠기지 않은 카드에 대해 과거 추세·계절성·현금흐름 위험을 반영한 추천 실행 월을 제시해야 한다. | 추천 월과 추천 근거를 표시하며 사용자는 하나 이상의 실행 월을 직접 선택하거나 `알아서 정해주세요`를 명시적으로 선택할 수 있다. | Highest |
| FR-SCN-019 | 사용자는 타임라인에서 카드의 실행 월을 직접 추가·해제·이동하고 변경 영향을 확인할 수 있어야 한다. | 비연속 월 선택을 포함한 변경 후 미리보기 상태와 변경 사실을 표시한다. | Highest |
| FR-SCN-020 | 하나의 카드는 하나 이상의 현금 유입·유출·비율·시점 이동 효과를 포함할 수 있어야 한다. | 효과를 추가·삭제해도 카드 단위로 저장되고 모든 활성 효과가 Simulation 입력에 포함된다. | Highest |
| FR-SCN-021 | 카드 선택 목록에는 아이콘·카드명·카테고리만 표시하고 세부 효과 입력은 카드 선택 후 설정 모달에서 제공해야 한다. | `전체·인력·매장/설비·판매/마케팅·자금/고정비·공급/운영·외부 변화·직접 입력`을 탐색하고 설정 모달에서 부정적·긍정적 효과와 필수 입력값을 확인한다. | Highest |
| FR-SCN-022 | 카드 저장 전 AI는 사용자가 입력한 복수 효과의 종합 영향을 문장으로 요약해야 한다. | 요약은 사용자 입력값만 설명하며 AI가 새 금액·날짜·예측값을 생성하지 않는다. | Highest |
| FR-SCN-023 | 자동 배치를 선택한 사용자는 카드의 허용 실행 월 범위 또는 허용 월 목록을 설정할 수 있어야 한다. | 추천·재탐색 결과가 허용 범위를 벗어나지 않고 직접 선택한 실행 월과 구분된다. | Highest |
| FR-SCN-025 | 사업장 업종에 맞는 카드 목록·설명·시각 요소를 제공할 수 있어야 한다. | 업종 정보가 없어도 공통 카드 흐름은 정상 동작한다. | Medium |
| FR-SCN-026 | 핵심 시뮬레이션은 `카드 선택 → 실행 월 선택 → 운영 유형 선택 → 카드 배치 → 결과`의 5단계로 진행해야 한다. | 현재 단계·완료 단계·다음 행동이 표시되고 이전 단계로 돌아가도 입력값이 유지된다. | Highest |
| FR-SCN-027 | 사용자는 최소 유지 잔액 정책으로 안정형·균형형·성장형 중 하나를 선택할 수 있어야 한다. | 각 유형의 최소 유지 잔액·산정 근거·예상 최저 잔액·위반 월 수를 선택 전에 확인한다. | Highest |
| FR-SCN-028 | 운영 유형은 예측값을 낙관·기준·보수적으로 바꾸는 가정으로 사용하지 않아야 한다. | 동일 카드·기간·가정의 현금흐름 계산값은 유형과 무관하며 유형에 따라 허용 최소 잔액과 배치 평가만 달라진다. | Highest |
| FR-SCN-029 | 카드 선택 상세는 예상 연쇄 효과·긍정/부정 방향·출처·불확실성·함께 쓰기 좋은 카드·충돌 카드를 안내할 수 있어야 한다. | 안내값은 프리셋 또는 근거 데이터와 구분되며 사용자가 확정하기 전 Simulation 입력값으로 사용되지 않는다. | High |
| FR-SCN-030 | 사용자는 카드별 실행 방식을 `USER_SELECTED` 또는 `AUTO_PLACED`로 선택해야 하며 직접 선택 시 하나 이상의 월을 비연속으로 지정할 수 있어야 한다. | `executionMonths`는 중복 없이 저장되고 `AUTO_PLACED` 결과는 사용자가 승인한 뒤 해당 ScenarioVersion에 고정된다. | Highest |
