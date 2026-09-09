import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, expect, it } from 'vitest'
import { App } from '@/app/App'

afterEach(() => {
  cleanup()
  window.history.replaceState(null, '', '/')
})

it('/dashboard에서 추가된 대시보드를 열고 기존 프로토타입 화면으로 이동한다', async () => {
  const user = userEvent.setup()
  render(
    <MemoryRouter initialEntries={['/dashboard']}>
      <App />
    </MemoryRouter>,
  )
  await screen.findByRole('region', { name: '적용 결과 요약' })
  await user.click(screen.getByRole('link', { name: '내 가게 진단' }))
  await waitFor(() => expect(window.location.hash).toBe('#first'))
  expect(screen.queryByRole('region', { name: '적용 결과 요약' })).not.toBeInTheDocument()
})
