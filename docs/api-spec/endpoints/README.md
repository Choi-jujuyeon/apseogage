# API 카테고리 목록

API 상세 명세는 23개 카테고리 파일로 관리한다. 현재 계획된 API ID는 총 105개이며, 승인된 API 추가·제거 시 이 수치와 목록을 같은 변경에서 갱신한다.

| 카테고리 | ID 범위 | 개수 | 명세 |
| --- | --- | ---: | --- |
| 인증 | `AUTH-01` ~ `AUTH-12` | 12 | [auth.md](auth.md) |
| 사업장 | `BIZ-01` ~ `BIZ-03` | 3 | [biz.md](biz.md) |
| 매장 | `STORE-01` ~ `STORE-05` | 5 | [store.md](store.md) |
| AI | `AI-01` ~ `AI-07` | 7 | [ai.md](ai.md) |
| 거래·분류 | `TX-01` ~ `TX-04` | 4 | [tx.md](tx.md) |
| 반복 탐지 | `REC-01` ~ `REC-03` | 3 | [rec.md](rec.md) |
| 카드·편집기 | `CARD-01` ~ `CARD-08` | 8 | [card.md](card.md) |
| Financial Twin | `TWIN-01` ~ `TWIN-06` | 6 | [twin.md](twin.md) |
| POS | `POS-01` ~ `POS-04` | 4 | [pos.md](pos.md) |
| 예정 수입·지출 | `SCH-01` ~ `SCH-04` | 4 | [sch.md](sch.md) |
| 정산·대사 | `SET-01` ~ `SET-04` | 4 | [set.md](set.md) |
| Simulation | `SIM-01` ~ `SIM-05` | 5 | [sim.md](sim.md) |
| 비동기 Job | `JOB-01` ~ `JOB-04` | 4 | [job.md](job.md) |
| Optimization | `OPT-01` ~ `OPT-03` | 3 | [opt.md](opt.md) |
| 결과·생명주기 | `RES-01` ~ `RES-06` | 6 | [res.md](res.md) |
| 백테스트 | `BT-01` ~ `BT-02` | 2 | [bt.md](bt.md) |
| 데이터 연결 | `DS-01` ~ `DS-06` | 6 | [ds.md](ds.md) |
| 동기화 | `SYNC-01` | 1 | [sync.md](sync.md) |
| 파일 Import | `IMP-01` ~ `IMP-03` | 3 | [imp.md](imp.md) |
| 시나리오 | `SCN-01` ~ `SCN-06` | 6 | [scn.md](scn.md) |
| 알림 | `ALT-01` ~ `ALT-07` | 7 | [alt.md](alt.md) |
| 대시보드 | `DASH-01` | 1 | [dash.md](dash.md) |
| 시스템 | `SYS-01` | 1 | [sys.md](sys.md) |
| **합계** |  | **105** |  |

## 작성 방법

1. 대상 카테고리 파일에서 해당 API ID 행의 상태를 `DRAFT`로 두고 Method, Path, 이름부터 정한다.
2. [상세 템플릿](../templates/endpoint.md)을 같은 카테고리 파일의 `상세 명세` 아래에 복사한다.
3. 관련 담당자가 요청·응답·오류 계약을 검토하면 `REVIEW`로 바꾼다.
4. 프런트엔드·백엔드 등 소비자 합의 후 `READY`로 바꾼다.
5. ID를 삭제하거나 다른 의미로 재사용하지 않는다.
