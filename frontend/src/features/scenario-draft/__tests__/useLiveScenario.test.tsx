import { act, cleanup, renderHook, waitFor } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { afterEach, expect, it, vi } from 'vitest'
import { useLiveScenario } from '../useLiveScenario'
const scope = { userId: 'usr_1', businessId: 'biz_1', storeId: 'str_1' }
const draft = {
  scenarioId: 'scn_1',
  name: '내 계획',
  status: 'DRAFT',
  scenarioVersion: 1,
  twinVersion: 3,
  horizonMonths: 12,
  cards: [],
  operatingPolicy: null,
}
afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})
function wrapper() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return ({ children }: { children: React.ReactNode }) => (
    <QueryClientProvider client={client}>{children}</QueryClientProvider>
  )
}
it('resumes existing draft without POST and hides it immediately on scope change', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input)
      if (init?.method === 'POST') throw Error('unexpected create')
      if (url.includes('biz_2')) return new Promise<Response>(() => {})
      return url.includes('?')
        ? Response.json({
            content: [{ scenarioId: 'scn_1' }],
            page: { totalElements: 1, totalPages: 1 },
          })
        : Response.json(draft, { headers: { ETag: '"1"' } })
    }),
  )
  const { result, rerender } = renderHook(
    ({ businessId }) => useLiveScenario({ ...scope, businessId }, 3, true),
    { wrapper: wrapper(), initialProps: { businessId: 'biz_1' } },
  )
  await waitFor(() => expect(result.current.draft?.scenarioId).toBe('scn_1'))
  rerender({ businessId: 'biz_2' })
  expect(result.current.draft).toBeUndefined()
})
it('retains one create key through uncertain retry and requires confirmed discard', async () => {
  const keys: string[] = []
  let attempts = 0
  let deleted = false
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      if (init?.method === 'POST') {
        keys.push(new Headers(init.headers).get('Idempotency-Key')!)
        if (++attempts === 1) throw Error('network')
        return Response.json({ scenarioId: 'scn_1' })
      }
      if (init?.method === 'DELETE') {
        deleted = true
        return new Response(null, { status: 204 })
      }
      return String(input).includes('?')
        ? Response.json({ content: [], page: { totalElements: 0, totalPages: 0 } })
        : Response.json(draft, { headers: { ETag: '"1"' } })
    }),
  )
  const { result } = renderHook(() => useLiveScenario(scope, 3, true), { wrapper: wrapper() })
  await waitFor(() => expect(result.current.loading).toBe(false))
  await act(async () => {
    await result.current.begin()
  })
  expect(result.current.error).toBeTruthy()
  await act(async () => {
    await result.current.begin()
  })
  expect(result.current.draft?.scenarioId).toBe('scn_1')
  expect(keys[0]).toBe(keys[1])
  await act(async () => {
    await result.current.discard(false)
  })
  expect(deleted).toBe(false)
  await act(async () => {
    await result.current.discard(true)
  })
  expect(deleted).toBe(true)
})
