# 연결된 로그인 수단 조회·해제 (FE-023)

작성일: 2026-09-13

Jira: S15P21A308-251 (FE-023)

근거 Requirement:
- FR-AUTH-011 — 사용자는 마이페이지에서 연결된 로그인 수단을 조회하고 **안전하게 해제**할 수 있어야 한다
- NFR-008 — 계좌번호·개인정보·CI·Token 원문을 로그·화면·API 응답에 남기지 않는다

관련 API:
- `AUTH-11` 연결된 로그인 수단 조회 · `AUTH-12` 로그인 수단 해제
- (이번 범위 아님) `AUTH-08`·`AUTH-09`·`AUTH-10` 본인인증·계정 연결

관련 Event:
- 없음

이전 Spec:
- [2026-09-13-local-auth-screens-fe001-1.md](2026-09-13-local-auth-screens-fe001-1.md) — 세션·`authFailure`·`Input` 사용 규칙을 그대로 따른다.
- [2026-09-11-portone-identity-verification.md](2026-09-11-portone-identity-verification.md) · 428 — 이 화면이 부르는 `AUTH-11`·`12` 를 만든 작업.

선행 의존성:
- S15P21A308-427·428 병합. 프론트 타입(`schema.d.ts`)에 `IdentitiesResponse`·`IdentityItem`·
  `IdentityUnlinkRequest`·`IdentityUnlinkResponse`·`Reauth` 가 그 커밋에서 생겼다.

## 고친 것

마이페이지 '연결' 탭의 로그인 수단 구획이 **통째로 하드코딩**이었다.

```
이메일   chulsoo.kim@example.com   사용 중   [비밀번호 바꾸기]
카카오   kakao_8842****            연결됨    [해제]
토스     연결하면 토스로도 …                  [연결]
...
본인인증  휴대폰 인증 · 2026.08.24   확인됨
```

이걸 `AUTH-11` 응답으로 바꾸고, '해제'를 `AUTH-12` 에 실제로 연결했다.

## 요구사항과 차이

- **'연결' 버튼은 채우지 않고 사유와 함께 비활성한다.** `AUTH-10` 계정 연결은 `AUTH-09` 에서
  `VERIFIED` 된 `identityVerificationId` 를 요구하고, 그 값을 받으려면 PortOne 브라우저 SDK 의
  `storeId`·`channelKey` 가 있어야 한다. **Secret 이라 임의로 만들지 않는다** (CLAUDE.md §9).
  버튼을 지우지도, 눌리는 것처럼 두지도 않는다 — `features/result-comparison/README.md` 가 세운
  선례("연동 전 버튼은 사유와 함께 비활성")를 따른다. 가짜 성공을 만들지 않는다.
- **'비밀번호 바꾸기' 액션을 뺐다.** 대응하는 계약이 없다. `AUTH-13`·`14` 는 메일 링크를 쓰는
  *재설정* 이지 로그인 상태에서의 *변경* 이 아니다. 없는 동작의 버튼을 남기지 않는다.
- **본인인증 줄에서 날짜를 지웠다.** `AUTH-11` 은 `identityVerified`(불리언)만 준다. 인증 *일시* 는
  계약에 없으므로 `2026.08.24` 같은 값을 만들지 않는다. `확인됨` / `미완료` 만 표시한다.
- **재인증은 `PASSWORD` 만 쓴다.** 계약은 `IDENTITY_VERIFICATION` 도 받지만 그쪽은 위와 같은
  이유로 막혀 있다. 비밀번호가 없는 계정(소셜 전용)은 해제 버튼을 누르면 **비밀번호를 묻는 대신**
  먼저 사유를 말한다.
- **해제 확인은 모달이 아니라 그 줄 아래로 펼쳐지는 입력이다.** 원본에 모달 컴포넌트가 없고,
  `Line` 이 이미 한 줄 단위라 그 아래로 여는 것이 기존 구조를 덜 흔든다.

API 변경 여부:
- 없음. Gateway·Auth 코드를 건드리지 않았다. 타입은 428 이 만든 것을 그대로 쓴다.

Event Contract 변경 여부:
- 없음.

## 목표

사장님이 마이페이지에서 **실제로 연결된** 로그인 수단을 보고, 쓰지 않는 수단을 비밀번호 확인을
거쳐 안전하게 뗄 수 있다. 뗄 수 없는 경우에는 그 이유를 그 자리에서 안다.

## 화면 규칙

- 식별자는 서버가 준 `maskedIdentifier` 를 **그대로** 쓴다. 화면에서 원문을 복원하지 않는다 (NFR-008).
- 비밀번호 입력값은 이 화면 state 에만 둔다. `authFailure` 는 서버 `message`·`details` 만 읽으므로
  입력값이 오류 문구에 섞이지 않는다.
- 해제 가능 여부의 화면 판정(`unlinkBlockedReason`)은 **안내일 뿐이고 판정은 서버가 한다.**
  화면이 막지 못한 경우도 서버가 `409 LAST_IDENTITY_NOT_REMOVABLE`·`401 REAUTH_REQUIRED` 로 거절한다.
- 목록을 못 불러오면 그 사실을 말한다. 샘플로 채우지 않는다.
- 같은 화면의 계좌·카드 구획에도 '해제' 가 있어, 로그인 수단 목록에 `role="group"` +
  `aria-label="로그인 수단"` 을 줬다. 확인 버튼은 보이는 글자("해제")를 유지하되
  `aria-label` 로 어느 수단인지 구분한다.

## 미결 — 해제 후 세션

`AUTH-12` 응답에는 새 토큰이 없다 (`AUTH-10` 은 준다). **지금 로그인에 쓴 수단을 해제했을 때
세션이 어떻게 되는지 계약이 정하지 않았다.**

이번 구현은 **세션을 임의로 끊지 않고 목록만 다시 읽는다.** 정해지지 않은 것을 화면이 먼저
결정하지 않는다. 계약이 정해지면 그때 맞춘다.

## 변경 파일

- 생성 `frontend/src/features/identity/{api.ts,useIdentity.ts,index.ts}`
- 생성 `frontend/src/features/identity/__tests__/{useIdentity.test.tsx,identity-screen.test.tsx}`
- 수정 `frontend/src/pages/ui/diagnostics.tsx` — MyPage 로그인 수단 구획과 본인인증 줄만

## 검증 기록

2026-09-13. 브랜치 `feature/fe-identity-management-S15P21A308-251`.

```
cd frontend && npx tsc --noEmit          # 통과
cd frontend && npm run lint              # 통과 (oxlint)
cd frontend && npm run test -- --run     # 39 files · 459 tests, 실패 0
```

`src/features/identity` 만: **14개 통과**.

`diagnostics.tsx` 는 파일 전체가 `@ts-nocheck` 라 타입 검사가 닿지 않는다. 화면 동작은
`#mypage` 렌더 테스트로 잡았다 — 마스킹 식별자 표시, 데모 값 부재, 본인인증 여부, 비활성 안내,
해제 요청 본문, 재인증 실패, 마지막 수단 차단, 목록 조회 실패.

**실행 중인 실제 서버로는 검증하지 않았다.** 서버는 전부 `fetch` 스텁이다. 시각 대조도 하지 않았다.
