# API 명세

이 디렉터리는 프로젝트 API 계약의 **Git 기준 원본(Source of Truth)** 이다.
Notion과 자동으로 연결하거나 생성하지 않으며, 개발 중 계약이 바뀌면 관련 Markdown을 코드와 함께 수정한다.

## 읽는 순서

1. [API 공통 규약](common.md)을 읽는다.
2. [카테고리 목록](endpoints/README.md)에서 작업 대상 파일을 찾는다.
3. 대상 API의 요청·응답·오류 계약을 확인한다.
4. 새 API를 추가할 때는 [엔드포인트 템플릿](templates/endpoint.md)을 복사한다.
5. Codex·Claude 등 에이전트를 사용할 때는 [에이전트 규칙](AGENT_RULES.md)을 함께 적용한다.

## 디렉터리 구성

```text
docs/api-spec/
├── README.md                  # 전체 안내와 수정 절차
├── common.md                  # 인증, 오류, 날짜, 금액 등 공통 계약
├── AGENT_RULES.md             # Codex·Claude 공통 작업 규칙
├── TEAM_AGENT_SETUP.md        # 팀원에게 공유할 에이전트 설정 안내
├── templates/
│   └── endpoint.md            # API 상세 명세 작성 템플릿
└── endpoints/
    ├── README.md              # 23개 카테고리 목차
    ├── auth.md
    ├── biz.md
    └── ...
```

## 상태 값

| 상태 | 의미 |
| --- | --- |
| `DRAFT` | 계약을 작성 중이며 구현 기준으로 사용할 수 없음 |
| `REVIEW` | 관련 담당자 검토 중 |
| `READY` | 구현·연동 기준으로 합의됨 |
| `DEPRECATED` | 새 사용을 중단하며 대체 API 또는 종료 일정을 명시해야 함 |

필수 항목이 모두 작성된 `READY` API만 신규 구현과 연동의 기준으로 사용한다.
`DRAFT`, `REVIEW`, `DEPRECATED`, `작성 필요`, `—`, `{placeholder}`가 남은 항목은 신규 구현 계약으로 사용하지 않는다.
`DEPRECATED` 항목은 기존 소비자의 전환을 위한 과거 계약과 종료 정보로만 참고한다.

## 수정 원칙

1. API 계약 변경과 해당 구현 변경은 가능하면 같은 브랜치와 Merge Request에서 처리한다.
2. 요청·응답 필드, 상태 코드, 오류 코드를 코드만 보고 임의로 추가하지 않는다.
3. 이미 공유된 API ID는 재사용하거나 다른 의미로 바꾸지 않는다.
4. API를 제거할 때는 행을 삭제하지 말고 `DEPRECATED`로 표시한 뒤 대체 API와 종료 일정을 적는다.
5. 공통 규칙이 바뀌면 `common.md`와 영향을 받는 모든 카테고리 파일을 함께 확인한다.
6. 명세와 구현이 충돌하면 한쪽을 조용히 맞추지 말고 Merge Request에 충돌 내용을 기록한다.
7. 승인된 API를 추가하거나 제거하면 23개 카테고리·105개 API라는 계획 수치와 카테고리 목차를 같은 변경에서 갱신한다.

## Merge Request 확인 목록

- [ ] `common.md`와 대상 카테고리 명세를 읽었다.
- [ ] 메서드, 경로, 인증, 요청, 응답, 오류 계약이 모두 기재됐다.
- [ ] 예시 JSON이 실제 계약과 일치한다.
- [ ] 프런트엔드·백엔드·AI 등 소비자에게 영향을 주는 변경을 설명했다.
- [ ] 관련 테스트 또는 계약 검증을 갱신했다.
- [ ] 새 API라면 `endpoints/README.md`의 개수와 링크를 확인했다.
