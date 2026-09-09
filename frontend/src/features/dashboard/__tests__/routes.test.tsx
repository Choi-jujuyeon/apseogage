import { act, cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { BrowserRouter } from 'react-router-dom'
import { afterEach, expect, it } from 'vitest'
import { App } from '@/app/App'

afterEach(() => {
  cleanup()
  window.history.replaceState(null, '', '/')
})

it('/#dash-plan에서 추가된 대시보드를 열고 기존 프로토타입 화면으로 이동한다', async () => {
  window.history.replaceState(null, '', '/#dash-plan')
  const user = userEvent.setup()
  render(
    <BrowserRouter>
      <App />
    </BrowserRouter>,
  )
  await screen.findByRole('region', { name: '적용 결과 요약' })
  await user.click(screen.getByRole('link', { name: '내 가게 진단' }))
  await waitFor(() => expect(window.location.hash).toBe('#first'))
  expect(screen.queryByRole('region', { name: '적용 결과 요약' })).not.toBeInTheDocument()
})

it('프로토타입 내부에서 #dash-plan으로 이동해도 추가된 대시보드로 전환한다', async () => {
  window.history.replaceState(null, '', '/#sim-empty')
  render(
    <BrowserRouter>
      <App />
    </BrowserRouter>,
  )

  expect(screen.getByText('아직 분석할 결과가 없어요')).toBeInTheDocument()

  act(() => {
    window.history.pushState(null, '', '/#dash-plan')
  })

  await screen.findByRole('region', { name: '적용 결과 요약' })
})
