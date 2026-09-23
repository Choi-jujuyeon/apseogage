import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { PrototypeV7App } from './PrototypeV7App'
import { LiveScenarioEditor } from '@/features/scenario-draft/LiveScenarioEditor'

vi.mock('@/features/scenario-draft/useLiveScenario', () => ({
  useLiveScenario: () => ({
    draft: { scenarioId: 'saved', scenarioVersion: 1, name: '이전 계획', twinVersion: 3, cards: [] },
    loading: false,
    dismiss: vi.fn(),
  }),
}))

vi.mock('@/features/twin/useTwin', () => ({
  useTwin: () => ({ simulationReady: false, loading: true, scope: undefined }),
}))
vi.mock('@/features/simulation-history', () => ({
  PrototypeHistory: ({ onNew }: { onNew?: () => void }) =>
    <button disabled={!onNew} onClick={onNew}>새 시뮬레이션 만들기</button>,
}))
beforeEach(() => { window.scrollTo = vi.fn() })
afterEach(() => { cleanup(); window.history.replaceState(null, '', '/') })

it('keeps restored drafts while allowing the guide to open card selection before preparation', async () => {
  const onGo = vi.fn()
  render(<QueryClientProvider client={new QueryClient()}>
    <LiveScenarioEditor view="sim-intro" onGo={onGo}
      scope={{ userId: 'u', businessId: 'b', storeId: 's' }}
      twinVersion={3} months={[]} simulationReady={false} />
  </QueryClientProvider>)
  expect(screen.getByText('이전 계획 · 저장된 초안')).toBeVisible()
  await userEvent.click(screen.getByRole('button', { name: /시뮬레이션 시작하기/ }))
  expect(onGo).toHaveBeenCalledWith('sim-pick')
  expect(screen.queryByText('분석 자료를 확인하고 있어요.')).not.toBeInTheDocument()
})

it.each([
  ['dash-plan', '다른 계획 만들기'],
  ['saved', '새 시뮬레이션 만들기'],
  ['sim-empty', '시뮬레이션 돌려보기'],
])('allows %s entry while readiness is unresolved and displays preparation', async (route, label) => {
  window.history.replaceState(null, '', `/#${route}`)
  render(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <PrototypeV7App />
  </QueryClientProvider>)
  const button = screen.getByRole('button', { name: label })
  expect(button).toBeEnabled()
  await userEvent.setup().click(button)
  expect(window.location.hash).toBe('#sim-intro')
  expect(screen.getByText('분석 자료를 확인하고 있어요.')).toBeVisible()
  expect(screen.queryByRole('button', { name: '계획 시작' })).not.toBeInTheDocument()
})
