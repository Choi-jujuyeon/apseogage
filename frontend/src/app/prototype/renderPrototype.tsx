import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import './designReadiness.test-fixture'
import { render } from '@testing-library/react'
import type { ReactElement } from 'react'
import { PrototypeV7App } from './PrototypeV7App'

/**
 * 프로토타입 화면을 앱과 같은 Provider 안에서 렌더한다.
 *
 * 앱 셸이 BIZ-04 로 사업장을 읽고(FE-002), 로그인 화면이 뮤테이션을 쓰므로(FE-001-1)
 * `QueryClientProvider` 없이는 렌더되지 않는다 — 실제 앱은 `main.tsx` 가 항상 감싼다.
 * 테스트마다 새 `QueryClient` 를 만들어 캐시가 넘어가지 않게 한다.
 */
export function renderPrototype(ui: ReactElement = <PrototypeV7App editorLive={false} />) {
  return render(
    <QueryClientProvider
      client={new QueryClient({
        defaultOptions: { mutations: { retry: false }, queries: { retry: false } },
      })}
    >
      {ui}
    </QueryClientProvider>,
  )
}
