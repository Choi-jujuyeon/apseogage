import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { AutomaticSimulationPreparation } from './AutomaticSimulationPreparation'
import { useTwin } from './useTwin'
import { twinApi } from './api'
vi.mock('./api', () => ({ twinApi: { current: vi.fn() } }))

vi.mock('./useTwin', () => ({ useTwin: vi.fn() }))
vi.mock('./TwinReport', () => ({ TwinNotice: () => <div>분석 상태 안내</div> }))
vi.mock('@/features/bank-connection/BankAccounts', () => ({
  Waiting: ({ label }: { label: string }) => <p role="status">{label}</p>,
}))
vi.mock('./TwinAnalysis', () => ({
  TwinAnalysis: ({ startFor, onDone }: { startFor?: { businessId: string }; onDone: (v: number) => void }) =>
    <button onClick={() => onDone(4)}>자동 분석 {startFor?.businessId}</button>,
}))
const selectVersion = vi.fn()
const refresh = vi.fn()
function state(patch: object = {}) {
  vi.mocked(useTwin).mockReturnValue({
    scope: { userId: 'u', businessId: 'b', storeId: 's' },
    data: { twin: { twinVersion: 3 }, baseline: { calculation: { status: 'NOT_READY' } } },
    simulationReady: false, selectVersion, refresh,
    ...patch,
  } as unknown as ReturnType<typeof useTwin>)
}
beforeEach(() => { vi.clearAllMocks(); vi.mocked(twinApi.current).mockResolvedValue({ twinVersion: 3 } as never); state() })
afterEach(cleanup)

it('never starts transaction analysis even for legacy data without estimation provenance', async () => {
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  expect(await screen.findByRole('alert')).toHaveTextContent('현재 자료로')
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
  expect(screen.queryByText('가정 확인하고 준비하기')).not.toBeInTheDocument()
})
it.each(['PENDING', 'RUNNING'])('waits for an existing %s calculation without starting another analysis', status => {
  state({ data: { twin: { twinVersion: 3 }, baseline: { calculation: { status } } } })
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  expect(screen.getByRole('status')).toBeVisible()
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
})

it('refreshes existing analysis without rebuilding when data is missing', async () => {
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  await screen.findByRole('alert')
  fireEvent.click(screen.getByRole('button', { name: '분석 상태 다시 확인' }))
  expect(refresh).toHaveBeenCalledOnce()
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
})
it('selects the latest saved Twin without rebuilding the store analysis', async () => {
  vi.mocked(twinApi.current).mockResolvedValue({ twinVersion: 4 } as never)
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  await waitFor(() => expect(selectVersion).toHaveBeenCalledWith(4))
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
})
it('never starts analysis while an existing Twin query is refetching', () => {
  state({ query: { isFetching: true } })
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
})
it('does not reclassify transactions for an already estimated baseline', async () => {
  state({ data: { twin: { twinVersion: 3 }, baseline: { estimationProvenance: { origin: 'SYSTEM_ESTIMATED' }, calculation: { status: 'NOT_READY' } } } })
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  await screen.findByRole('alert')
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
})

it('keeps read failures recoverable without starting a write request', () => {
  state({ error: new Error('network') })
  const cancel = vi.fn()
  render(<AutomaticSimulationPreparation onCancel={cancel} />)
  expect(screen.getByText('분석 상태 안내')).toBeVisible()
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: '카드 선택으로 돌아가기' }))
  expect(cancel).toHaveBeenCalledOnce()
})
