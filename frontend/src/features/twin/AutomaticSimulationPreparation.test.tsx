import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { AutomaticSimulationPreparation } from './AutomaticSimulationPreparation'
import { useTwin } from './useTwin'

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
beforeEach(() => { vi.clearAllMocks(); state() })
afterEach(cleanup)

it('starts automatic analysis for the selected store without manual assumption confirmation', () => {
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  expect(screen.getByRole('button', { name: '자동 분석 b' })).toBeVisible()
  expect(screen.queryByText('가정 확인하고 준비하기')).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: '자동 분석 b' }))
  expect(selectVersion).toHaveBeenCalledWith(4)
  expect(screen.getByRole('status')).toHaveTextContent('자동으로 준비')
})

it.each(['PENDING', 'RUNNING'])('waits for an existing %s calculation without starting another analysis', status => {
  state({ data: { twin: { twinVersion: 3 }, baseline: { calculation: { status } } } })
  render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  expect(screen.getByRole('status')).toBeVisible()
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
})

it('does not rebuild endlessly or assume readiness when the new analysis lacks data', () => {
  const view = render(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  fireEvent.click(screen.getByRole('button', { name: '자동 분석 b' }))
  state({ data: { twin: { twinVersion: 4 }, baseline: { calculation: { status: 'NOT_READY' } } } })
  view.rerender(<AutomaticSimulationPreparation onCancel={vi.fn()} />)
  expect(screen.getByRole('alert')).toHaveTextContent('현재 자료로')
  expect(screen.queryByRole('button', { name: /자동 분석/ })).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: '분석 상태 다시 확인' }))
  expect(refresh).toHaveBeenCalledOnce()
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
