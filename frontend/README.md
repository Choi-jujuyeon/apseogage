# 앞서가게 Frontend

원본 프로토타입과 동일한 React 18.3.1, TypeScript, Vite 기반의 앞서가게 웹 애플리케이션이다.

## 실행

Node.js 24를 사용한다.

```bash
npm ci
npm run dev
```

## 검증

```bash
npm run lint
npm run typecheck
npm run test
npm run build
```

## 구조

기능과 도메인에 관련 코드가 모이도록 Feature-Sliced Design을 경량 적용한다.

```text
src/
├─ app/                  # 앱 초기화, Provider, 프로토타입 컨트롤러, 전역 스타일·테스트 설정
│  ├─ providers/
│  ├─ prototype/
│  ├─ styles/
│  └─ test/
├─ pages/                # URL에 대응하는 화면
├─ features/             # 사용자 행동 단위 기능
├─ entities/             # 공유 비즈니스 개념
└─ shared/
   ├─ api/               # 공통 HTTP 클라이언트와 생성된 OpenAPI 타입
   ├─ lib/               # 목적별 순수 유틸리티
   └─ ui/                # 비즈니스 로직 없는 공통 UI
```

상세한 배치 및 의존성 규칙은 [`src/README.md`](src/README.md)를 따른다. 내부 경로는
`@/` 별칭을 사용하며, slice 외부에서는 각 폴더의 `index.ts` 공개 API를 통해 접근한다.

## 상태 관리

- 서버 상태·캐시: TanStack Query
- 여러 화면에서 공유하는 클라이언트 상태: Zustand
- 한 컴포넌트 안에서 끝나는 UI 상태: React 로컬 상태

서버 응답을 Zustand에 복제하지 않는다. API별 query key와 query function은 사용하는
도메인의 `api` 세그먼트에 함께 둔다.

## 스타일링

- 컴포넌트 스타일은 같은 폴더의 `*.module.css`에 둔다.
- 색상, 간격, 글꼴 같은 전역 디자인 토큰은 `app/styles`에서 CSS custom property로 관리한다.
- reset과 문서 기본값 외의 화면 스타일을 전역 CSS에 추가하지 않는다.
- Tailwind CSS는 사용하지 않는다.

## API 타입 생성

실행 중인 Gateway API에서 생성:

```bash
npm run api:types
```

Gateway가 생성한 OpenAPI 파일에서 생성:

```bash
npm run api:types:file
```

생성 결과는 `src/shared/api/schema.d.ts`이며 직접 수정하지 않는다.

## v7 프로토타입

제공된 오프라인 v7 프로토타입은 화면·동작·문구·수치를 바꾸지 않고 TypeScript/React
모듈로 옮겼다. 앱 컨트롤러는 `src/app/prototype`, 화면은
`src/pages/ui`, 목 데이터는 `src/entities/model`, 공통 UI와 런타임
호환 계층은 각각 `src/shared/ui`, `src/shared/lib`에 둔다. 원본 이미지와 글꼴은
`public/assets/prototype-v7`에서 로컬로 제공한다.

원본 HTML에서 동일한 결과물을 다시 추출해야 할 때만 아래 명령을 사용한다.

```bash
node scripts/migrate-prototype-v7.mjs "<오프라인 프로토타입 HTML 경로>"
```

현재 산출물이 원본에서 추출될 내용과 완전히 같은지 확인:

```bash
node scripts/migrate-prototype-v7.mjs "<오프라인 프로토타입 HTML 경로>" --verify
```

생성된 프로토타입 모듈은 원본 동작 보존을 우선하는 호환 코드다. 기능을 변경할 때는
생성 스크립트와 테스트를 함께 수정하고, `npm run test`로 34개 화면 렌더링과 주요
화면 전환을 확인한다.
