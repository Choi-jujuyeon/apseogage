# Internal — Notification Service

> 제공: Notification Service · 소비: Gateway
>
> 호출 규약은 [`common.md` §13](../common.md#13-내부-호출-규약-internal-rest)을 따른다.

> [!WARNING]
> **이 파일은 골격이다.** 소비자(Gateway)가 무엇을 필요로 하는지만 적혀 있다.
> 실제 계약은 `notification` 스키마 소유자가 채운다.

| ID | 용도 | 소비자 | 상태 |
|---|---|---|---|
| `NOTI-I01` | Alert 목록 조회 | Gateway | **미작성** |
| `NOTI-I02` | Alert 읽음 처리 | Gateway | **미작성** |
| `NOTI-I03` | 알림 Preference 조회·변경 | Gateway | **미작성** |

---

## 소비자가 필요로 하는 것

```
CLAUDE.md §5   Notification = Kafka Consumer + Internal REST(Alert 조회·읽음·Preference)
CLAUDE.md §5   Alert 외 도메인 데이터 소유 금지
```

Notification은 **Kafka Consumer로 알림을 만들고**, 조회·읽음·설정은 Internal REST로 제공한다. 공개 API `ALT-01`~`ALT-07`(박재명)이 Gateway를 통해 이 계약을 소비한다.

| 공개 API | 필요한 내부 호출 |
|---|---|
| `ALT-01`~`ALT-03` | Alert 목록·상세 조회 |
| `ALT-04`~`ALT-05` | 읽음 처리 (단건·전체) |
| `ALT-06`~`ALT-07` | Preference 조회·변경 |

| 항목 | 소비자 요구 |
|---|---|
| 범위 | `X-User-Id`·`X-Business-Id`로 격리 (§13.2) |
| 심각도 | `INFO` / `WARNING` / `CRITICAL` (CLAUDE.md §14) |
| 타임아웃 | 2초. 알림 목록이 늦으면 대시보드가 늦다 |
| 실패 시 | **화면을 막지 않는다.** 알림 영역만 비우고 나머지는 렌더링 |

### 결정해야 할 것

1. **공개 API 필드와 내부 계약 필드를 같게 둘지** — Gateway가 단순 프록시인지, 변환하는지
2. **읽음 처리의 멱등성** — 같은 요청이 두 번 와도 안전한지
3. **Dedup·Cooldown 결과를 노출할지** — 억제된 알림을 사용자가 알아야 하는가

### 골격만 남긴 이유

`notification` 스키마와 Dedup·Cooldown 규칙은 Notification 담당 영역이다. `ALT-01~07` 명세 책임자는 박재명이므로, **공개 API와 내부 계약의 필드 매핑은 두 분이 함께 정하는 편이 맞다.**

`SCR-14`·`SCR-15` 화면이 이 계약을 기다린다.
