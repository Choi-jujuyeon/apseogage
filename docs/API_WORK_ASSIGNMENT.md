# API 업무 분담 v1.5

> 구현 검토 대상 105건 기준. `DEPRECATED` 7건은 신규 구현 수에서 제외한다.

| 담당자 | 구현 검토 API 수 | 담당 ID | 비고 |
| --- | ---: | --- | --- |
| 박재명 팀장 | 19 | ALT-01, ALT-02, ALT-03, ALT-04, ALT-05, ALT-06, ALT-07, DASH-01, RES-01, RES-02, RES-03, RES-04, SCN-01, SCN-02, SCN-03, SCN-04, SCN-05, SCN-06, SYS-01 |  |
| 최주연 | 22 | AUTH-01, AUTH-02, AUTH-03, AUTH-04, AUTH-05, AUTH-06, AUTH-07, AUTH-08, AUTH-09, AUTH-10, AUTH-11, AUTH-12, AUTH-13, AUTH-14, BIZ-01, BIZ-02, BIZ-03, STORE-01, STORE-02, STORE-03, STORE-04, STORE-05 |  |
| 박상은 | 15 | CARD-01, CARD-02, CARD-03, CARD-04, CARD-05, CARD-06, CARD-07, CARD-08, REC-01, REC-02, REC-03, TX-01, TX-02, TX-03, TX-04 | AI-01~05 이력 관리(신규 구현 제외) |
| 김민서 | 15 | POS-01, POS-02, POS-03, SCH-01, SCH-02, SCH-03, SCH-04, SET-01, SET-02, SET-03, SET-04, TWIN-01, TWIN-02, TWIN-03, TWIN-05 |  |
| 최태선 | 16 | AI-08, AI-09, BT-01, BT-02, JOB-01, JOB-02, JOB-03, JOB-04, OPT-01, OPT-02, OPT-03, RES-05, RES-06, SIM-01, SIM-02, SIM-03 | SIM-04~05 이력 관리(신규 구현 제외) |
| 고대영 | 18 | AI-06, AI-07, AI-10, AI-11, AI-12, DS-01, DS-02, DS-03, DS-04, DS-05, DS-06, IMP-01, IMP-02, IMP-03, POS-04, SYNC-01, TWIN-04, TWIN-06 |  |
| **합계** | **105** |  |  |

## 협업 기준

- 카테고리 담당자는 API 계약 초안을 관리하되, 소비하는 FE와 소유 DB·AI 담당자가 함께 `READY` 전환을 승인한다.
- 신규 API 5건은 AUTH-13~14(최주연), AI-10~12(고대영)에게 배정한다.
- 카드 실행 월 계약은 박상은·박재명·최태선이 함께 검토한다.
- SAVED 재평가는 박재명(RES-04/SCN)과 최태선(Job/Simulation)이 함께 검토한다.
