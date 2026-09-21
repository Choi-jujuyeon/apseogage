import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { ClassifyDialog } from '../ClassifyDialog'
import { transactionReviewApi } from '../api'
import type { Transaction } from '../model'
vi.mock('../api', () => ({ transactionReviewApi: { suggest: vi.fn(), update: vi.fn() } }))
const row = {
  eventId: 'cfe_1',
  category: 'UNKNOWN',
  direction: 'OUT',
  amount: 10,
  status: 'OBSERVED',
  sourceType: 'BANK',
  eventType: 'BANK_TRANSACTION',
  excluded: false,
  oneTime: false,
  memo: null,
  counterparty: null,
  needsReview: true,
  classificationSource: 'UNCLASSIFIED',
} as Transaction
const scope = { businessId: 'biz_1', storeId: 'str_1', contextKey: 'usr_1' }
function mount() {
  return render(
    <ClassifyDialog
      scope={scope}
      row={row}
      onClose={vi.fn()}
      onSaved={vi.fn()}
      onUncertain={vi.fn()}
    />,
  )
}
afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})
it('shows proposal without saving, requires selection and explicit confirmation', async () => {
  vi.mocked(transactionReviewApi.suggest).mockResolvedValue({
    transactionId: 'cfe_1',
    category: 'PAYROLL',
    confidence: 0.91,
    source: 'AI_INTERPRETED',
    reason: '급여 용어 근거',
    needsConfirmation: true,
  })
  mount()
  expect(transactionReviewApi.suggest).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: '분류 제안 확인' }))
  expect(await screen.findByText('급여 용어 근거')).toBeInTheDocument()
  expect(transactionReviewApi.update).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: '제안 분류 선택' }))
  expect(transactionReviewApi.update).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: '이번 거래만 변경' }))
  await waitFor(() =>
    expect(transactionReviewApi.update).toHaveBeenCalledWith(scope, 'cfe_1', {
      applyScope: 'THIS_ONLY',
      category: 'PAYROLL',
    }),
  )
})
it('keeps manual classification available when suggestion fails', async () => {
  vi.mocked(transactionReviewApi.suggest).mockRejectedValue(new Error('AI 연결 실패'))
  mount()
  fireEvent.click(screen.getByRole('button', { name: '분류 제안 확인' }))
  expect(await screen.findByText('AI 연결 실패')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /인건비/ })).toBeEnabled()
  expect(transactionReviewApi.update).not.toHaveBeenCalled()
})
it('does not present unknown as an applicable suggestion', async () => {
  vi.mocked(transactionReviewApi.suggest).mockResolvedValue({
    transactionId: 'cfe_1',
    category: 'UNKNOWN',
    confidence: 0,
    source: 'UNCLASSIFIED',
    reason: '근거 부족',
    needsConfirmation: true,
  })
  mount()
  fireEvent.click(screen.getByRole('button', { name: '분류 제안 확인' }))
  expect(await screen.findByText('근거 부족')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: '제안 분류 선택' })).not.toBeInTheDocument()
})

it('ignores suggestion completion after dialog closes', async () => {
  let resolve!: (value: Awaited<ReturnType<typeof transactionReviewApi.suggest>>) => void
  vi.mocked(transactionReviewApi.suggest).mockReturnValue(
    new Promise((done) => {
      resolve = done
    }),
  )
  const view = mount()
  fireEvent.click(screen.getByRole('button', { name: '분류 제안 확인' }))
  view.unmount()
  resolve({
    transactionId: 'cfe_1',
    category: 'PAYROLL',
    confidence: 0.91,
    source: 'AI_INTERPRETED',
    reason: '늦은 응답',
    needsConfirmation: true,
  })
  await Promise.resolve()
  expect(transactionReviewApi.update).not.toHaveBeenCalled()
  expect(screen.queryByText('늦은 응답')).not.toBeInTheDocument()
})
