import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it } from 'vitest'
import { App } from '@/app/App'
import { AppProviders } from '@/app/providers'
import { queryClient } from '@/app/providers/query-client'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'

afterEach(() => {
  cleanup()
  queryClient.clear()
  window.history.replaceState(null, '', '/')
})

it('/#dash-plan은 현재 적용 결과가 없을 때 예시 계획으로 대체하지 않는다', () => {
  window.history.replaceState(null, '', '/#dash-plan')
  render(
    <AppProviders>
      <App />
    </AppProviders>,
  )
  expect(screen.getByText('현재 적용 계획의 결과를 확인할 수 없어요.')).toBeInTheDocument()
  expect(screen.getByText('맞춤 계획 일정')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '계획 수정하기' })).toBeDisabled()
  expect(screen.getByRole('button', { name: '다른 계획 만들기' })).toBeDisabled()
  expect(screen.queryByRole('img', { name: /비교 보기/ })).not.toBeInTheDocument()
})

it('기존 디자인 컴포넌트의 명시적인 예시 비교·전망 전환을 보존한다', async () => {
  const user = userEvent.setup()
  const Dashboard = prototypeWindow.Dashboard
  render(<Dashboard applied="예시 계획" />)
  expect(screen.getByRole('img', { name: /비교 보기/ })).toBeInTheDocument()
  expect(screen.getByText('월별 수치를 표로 보기')).toBeInTheDocument()
  expect(screen.getByText('상세 수치와 데이터 기준')).toBeInTheDocument()

  await user.click(screen.getByRole('button', { name: '전망 보기' }))
  expect(screen.getByRole('img', { name: /전망 보기/ })).toBeInTheDocument()
})
