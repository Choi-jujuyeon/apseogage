import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, expect, it } from 'vitest'
import App from '../../../App'

afterEach(cleanup)

it('루트에서 구현된 대시보드를 열고 기존 화면에서도 SCR-05 링크로 돌아온다', async () => {
  const user = userEvent.setup()
  render(
    <MemoryRouter initialEntries={['/']}>
      <App />
    </MemoryRouter>,
  )
  await screen.findByRole('region', { name: '적용 결과 요약' })
  await user.click(screen.getByRole('link', { name: '내 가게 진단' }))
  expect(screen.getByText('Phase 1 Skeleton')).toBeInTheDocument()
  await user.click(screen.getByRole('link', { name: 'SCR-05' }))
  await screen.findByRole('region', { name: '적용 결과 요약' })
  expect(screen.queryByText('Phase 1 Skeleton')).not.toBeInTheDocument()
})
