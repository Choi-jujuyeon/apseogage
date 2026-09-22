import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { TwinAssumptionsDialog } from './TwinAssumptionsDialog'
import { PaymentFields } from './AssumptionFields'
import type { PaymentDraft } from './assumptions'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})
// 폼이 관측된 정산에서 조건을 역산해 제안하므로 REC-01 조회를 쓴다 (Spec 2026-09-22 §A).
// 실제 앱은 AppProviders 가 항상 감싼다. 조회가 실패해도 폼은 열려야 한다 — 그 상태로 검증한다.
function dialog(onClose = vi.fn(), basis?: unknown) {
  return render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <TwinAssumptionsDialog
        scope={{ userId: 'usr_1', businessId: 'biz_1', storeId: 'str_1' }}
        twin={{ baseDate: '2026-09-16', twinVersion: 18 }}
        baseline={{ minimumReserveAmount: 3000, forecastBasis: basis } as never}
        onClose={onClose}
        onSaved={vi.fn()}
      />
    </QueryClientProvider>,
  )
}
it('offers only frozen opaque held-card evidence with explicit treatment and cost occurrence', async () => {
  dialog(vi.fn(), { heldCardEvidence: [{ evidenceKey: 'hce_revision_1', sourceId: 'ds_1', kind: 'TRANSACTION', amount: 30000, date: '2026-09-12', status: 'APPROVED', billed: false, paymentStatus: 'UNPAID' }], dataProvenance: { kinds: ['TEST_FIXTURE'], testDataBased: true, datasets: [{ datasetVersion: 'pos-v1', manifestHash: 'a'.repeat(64) }] } })
  expect(screen.getByText(/테스트 자료 기반/)).toBeInTheDocument()
  expect(screen.getByText(/Twin 18 · 테스트 자료 기반/)).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '지급 일정 추가' }))
  expect(screen.getByLabelText('보유 카드 근거')).toHaveTextContent('30,000원')
  await userEvent.selectOptions(screen.getByLabelText('보유 카드 근거'), 'hce_revision_1')
  expect(screen.getByLabelText('보유 카드 처리 방식')).toHaveValue('')
})
it('clears treatment as an omitted optional field before reselecting frozen evidence', async () => {
  const update = vi.fn()
  const payment: PaymentDraft = { id: 'pay_1', category: 'OTHER', amount: '30000', dueDate: '2026-09-20', state: 'PENDING', heldCardEvidenceKey: 'hce_old', heldCardPaymentTreatment: 'ADDITIONAL_OBLIGATION' }
  const evidence = [
    { evidenceKey: 'hce_old', sourceId: 'ds_1', kind: 'TRANSACTION' as const, amount: 30000, date: '2026-09-12', status: 'APPROVED', billed: false, paymentStatus: 'UNPAID' },
    { evidenceKey: 'hce_new', sourceId: 'ds_2', kind: 'TRANSACTION' as const, amount: 30000, date: '2026-09-13', status: 'APPROVED', billed: false, paymentStatus: 'UNPAID' },
  ]
  const view = render(<PaymentFields payment={payment} update={update} remove={vi.fn()} twin={{} as never} evidence={evidence} />)
  await userEvent.selectOptions(screen.getByLabelText('보유 카드 근거'), '')
  expect(update).toHaveBeenCalledOnce()
  expect(update.mock.calls[0]![0].heldCardPaymentTreatment).toBeUndefined()
  view.rerender(<PaymentFields payment={update.mock.calls[0]![0]} update={update} remove={vi.fn()} twin={{} as never} evidence={evidence} />)
  await userEvent.selectOptions(screen.getByLabelText('보유 카드 근거'), 'hce_new')
  expect(update.mock.calls[1]![0].heldCardPaymentTreatment).toBeUndefined()
  expect(update.mock.calls[1]![0].heldCardEvidenceKey).toBe('hce_new')
})
it('shows unsupported decimal precision visibly and never sends a silently rounded value', async () => {
  const fetcher = vi.fn()
  vi.stubGlobal('fetch', fetcher)
  dialog()
  fireEvent.change(screen.getByLabelText('월 매출 성장률 (%)'), {
    target: { value: '12.123456789012345678901234567890123456789' },
  })
  fireEvent.click(screen.getByLabelText('입력한 가정을 확인했어요'))
  fireEvent.click(screen.getByRole('button', { name: '확인하고 저장' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('정밀도')
  expect(screen.getByLabelText('월 매출 성장률 (%)')).toHaveValue(
    '12.123456789012345678901234567890123456789',
  )
  // 폼은 열릴 때 REC-01 을 읽어 정산 조건을 제안한다. 여기서 막아야 하는 것은 **저장**이다 —
  // 지원하지 않는 정밀도가 서버로 나가지 않는다는 것이 이 테스트의 단정이다.
  expect(fetcher.mock.calls.some(([url]) => String(url).includes('/assumptions'))).toBe(false)
  expect(screen.getByText(/서버가 확인한 최소 유지 잔액: 3,000원/)).toBeInTheDocument()
  expect(screen.getByRole('link', { name: '설정에서 확인' })).toHaveAttribute('href', '#mypage')
})
it('uses the shared focus trap, keyboard escape and opener focus restoration', async () => {
  const user = userEvent.setup()
  const close = vi.fn()
  const opener = document.createElement('button')
  opener.textContent = '열기'
  document.body.append(opener)
  opener.focus()
  const view = dialog(close)
  expect(screen.getByRole('dialog', { name: '기본 예상 가정 확인' })).toContainElement(
    document.activeElement as HTMLElement,
  )
  await user.keyboard('{Escape}')
  expect(close).toHaveBeenCalledOnce()
  view.unmount()
  await waitFor(() => expect(opener).toHaveFocus())
  opener.remove()
})
