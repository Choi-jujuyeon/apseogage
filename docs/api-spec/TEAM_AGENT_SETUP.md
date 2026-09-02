# 팀원용 Codex·Claude 설정 안내

API 작업을 시작하기 전에 각 팀원이 자신의 에이전트에게 아래 문구를 전달한다.

## 그대로 복사해서 보낼 문구

```text
이 저장소에서 API 관련 작업을 시작하기 전에 다음 문서를 순서대로 읽어줘.

1. docs/api-spec/AGENT_RULES.md
2. docs/api-spec/README.md
3. docs/api-spec/common.md
4. 이번 작업과 관련된 docs/api-spec/endpoints/*.md

Git의 docs/api-spec/가 API 계약의 기준 원본이야.
필수 항목이 모두 작성된 READY API만 신규 구현 계약으로 사용하고, DRAFT·REVIEW·DEPRECATED 또는 placeholder가 남은 항목은 구현 기준으로 사용하지 마.
명세에 없는 필드를 임의로 만들지 말고, 코드와 명세가 충돌하면 구현 전에 충돌 내용을 알려줘.
API 계약을 변경하는 작업이라면 코드와 관련 Markdown을 함께 수정하고, 완료 전에 요청·응답·오류 예시가 실제 코드와 일치하는지 확인해줘.
```

## 개인 하네스에 고정하는 방법

팀원의 로컬 `AGENTS.md` 또는 `CLAUDE.md`가 이미 있다면 덮어쓰지 말고 아래 블록만 추가한다.
이 두 파일은 개인 도구 설정일 수 있으므로 저장소에서 강제로 배포하지 않는다.

```md
## Shared API specification rule

Before any API-related task, read:

1. `docs/api-spec/AGENT_RULES.md`
2. `docs/api-spec/README.md`
3. `docs/api-spec/common.md`
4. The relevant file under `docs/api-spec/endpoints/`

Treat `docs/api-spec/` as the source of truth, but use only fully populated `READY` APIs as contracts for new implementation. `DRAFT`, `REVIEW`, `DEPRECATED`, and placeholder values are not approved contracts for new work. Do not invent undocumented fields. Report code/spec conflicts before implementation, and update the relevant Markdown whenever an approved API contract changes.
```

- Codex 사용자는 위 블록을 로컬 `AGENTS.md`에 추가한다.
- Claude Code 사용자는 위 블록을 로컬 `CLAUDE.md`에 추가한다.
- 두 도구를 모두 쓰면 두 파일에 같은 블록을 추가한다.
- Notion 토큰이나 별도 Connection은 필요하지 않다.
