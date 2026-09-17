# API 카테고리 목록

> 기준 버전: v1.5 · 23개 카테고리 · 등록 122건 · 구현 검토 109건 · DEPRECATED 13건
>
> **2026-09-14 (BE-033, 팀 확인 대기)**: `OPT-01`·`OPT-03`을 `DEPRECATED`로 전환했다(대체: `CARD-06`·`CARD-07`). `OPT-02`는 유지한다.
>
> **주의 — 수치 불일치(기존 문제, 이번 변경으로 생긴 것이 아님)**: 이 표(122/109/13)와 [`../README.md`](../README.md) §7의 계획 수치(124/108/16)가 서로 다르고, 두 값 모두 `endpoints/*.md`의 실제 `DEPRECATED` 표 행 수(19)와 맞지 않는다. 이 표는 `ai.md`의 `AI-10`·`AI-12`·`AI-13`을 `DEPRECATED`로 세지 않는다. 어느 쪽을 정본으로 삼을지는 **임의로 정하지 않고** 명세 책임자 합의가 필요하다.

| 카테고리 | 파일 | 등록 | 구현 검토 | DEPRECATED |
| --- | --- | ---: | ---: | ---: |
| AI·설명 API | [ai.md](ai.md) | 13 | 8 | 5 |
| 알림 API | [alt.md](alt.md) | 7 | 7 | 0 |
| 인증 API | [auth.md](auth.md) | 14 | 14 | 0 |
| 사업장 API | [biz.md](biz.md) | 4 | 4 | 0 |
| 백테스트 API | [bt.md](bt.md) | 2 | 2 | 0 |
| 카드·편집기 API | [card.md](card.md) | 10 | 10 | 0 |
| 대시보드 API | [dash.md](dash.md) | 1 | 1 | 0 |
| 데이터 소스 API | [ds.md](ds.md) | 8 | 8 | 0 |
| Import API | [imp.md](imp.md) | 3 | 3 | 0 |
| 비동기 Job API | [job.md](job.md) | 4 | 4 | 0 |
| 개선안 탐색 API | [opt.md](opt.md) | 3 | 1 | 2 |
| POS 연결 API | [pos.md](pos.md) | 8 | 4 | 4 |
| 반복 거래 API | [rec.md](rec.md) | 3 | 3 | 0 |
| 결과·생명주기 API | [res.md](res.md) | 6 | 6 | 0 |
| 예정 현금흐름 API | [sch.md](sch.md) | 4 | 4 | 0 |
| 시나리오 API | [scn.md](scn.md) | 6 | 6 | 0 |
| 정산·대사 API | [set.md](set.md) | 4 | 4 | 0 |
| 시뮬레이션 API | [sim.md](sim.md) | 5 | 3 | 2 |
| 매장 API | [store.md](store.md) | 5 | 5 | 0 |
| 동기화 API | [sync.md](sync.md) | 1 | 1 | 0 |
| 시스템 API | [sys.md](sys.md) | 1 | 1 | 0 |
| Financial Twin API | [twin.md](twin.md) | 6 | 6 | 0 |
| 거래·분류 API | [tx.md](tx.md) | 10 | 10 | 0 |
| **합계** |  | **128** | **115** | **13** |

> 2026-09-17 (S15P21A308-265 / BE-014): `TX-10` 을 더하면서 `tx.md` 행을 실제 등록 행수에 맞췄다(8 → 10).
> `S15P21A308-242`(BE-011)가 `TX-06~09` 를 더하며 4 → 8 로 올렸는데 그 시점의 실제 행은 9 였다 — 이 행은 그 전부터 1건 적게 적혀 있었다.
> 이 표의 합계는 `endpoints/` 의 실제 등록 행수(132)와 아직 다르다. 이번에 만진 행만 고쳤고 나머지 카테고리는 세지 않았다.

## 상태 원칙

- `REVIEW`: 요구사항·프로토타입을 반영했으며 FE·BE·AI·DB 담당자 합의 전 상태다.
- `READY`: 담당자 합의와 계약 검증이 끝난 뒤 MR에서 변경한다.
- `DEPRECATED`: 신규 구현·호출 금지. ID는 추적을 위해 삭제하거나 재사용하지 않는다.
