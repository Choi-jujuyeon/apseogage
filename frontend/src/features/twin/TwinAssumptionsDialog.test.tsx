import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { TwinAssumptionsDialog } from './TwinAssumptionsDialog'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})
function dialog(onClose = vi.fn()) {
  return render(
    <TwinAssumptionsDialog
      scope={{ userId: 'usr_1', businessId: 'biz_1', storeId: 'str_1' }}
      twin={{ baseDate: '2026-09-16', twinVersion: 18 }}
      baseline={{ minimumReserveAmount: 3000 }}
      onClose={onClose}
      onSaved={vi.fn()}
    />,
  )
}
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
  expect(fetcher).not.toHaveBeenCalled()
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
