import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it } from 'vitest'
import { App } from '@/app/App'
import { AppProviders } from '@/app/providers'
import { queryClient } from '@/app/providers/query-client'

afterEach(() => {
  cleanup()
  queryClient.clear()
  window.history.replaceState(null, '', '/')
})

it('/#dash-plan에서 원본 화면 안에 추가 분석 기능만 표시한다', async () => {
  window.history.replaceState(null, '', '/#dash-plan')
  const user = userEvent.setup()
  render(
    <AppProviders>
      <App />
    </AppProviders>,
  )
  expect(screen.getByText('앞으로 1년, 돈이 모자라는 달 없이 버틸 수 있어요.')).toBeInTheDocument()
  expect(screen.getByText('맞춤 계획 일정')).toBeInTheDocument()
  expect(screen.getByRole('img', { name: /비교 보기/ })).toBeInTheDocument()
  expect(screen.getByText('월별 수치를 표로 보기')).toBeInTheDocument()
  expect(screen.getByText('상세 수치와 데이터 기준')).toBeInTheDocument()

  await user.click(screen.getByRole('button', { name: '전망 보기' }))
  expect(screen.getByRole('img', { name: /전망 보기/ })).toBeInTheDocument()
})
