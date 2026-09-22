import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it } from 'vitest'
import { App } from '@/app/App'
import { AppProviders } from '@/app/providers'
import { queryClient } from '@/app/providers/query-client'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'
import { monthDetailHash, readMonthCursor } from '@/features/twin/monthSelection'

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
  expect(screen.getByText('로그인한 뒤 확인해 주세요.')).toBeInTheDocument()
  expect(screen.queryByLabelText('맞춤 계획 일정')).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: '계획 수정하기' })).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: '다른 계획 만들기' })).toBeDisabled()
  expect(screen.queryByRole('img', { name: /비교 보기/ })).not.toBeInTheDocument()
})

it('상단 시뮬레이션 메뉴는 실제 적용 계획을 열고 하위 실행 메뉴는 편집 진입을 유지한다', async () => {
  window.history.replaceState(null, '', '/#first')
  render(
    <AppProviders>
      <App />
    </AppProviders>,
  )
  await userEvent.click(screen.getByRole('button', { name: '시뮬레이션 대시보드' }))
  expect(window.location.hash).toBe('#dash-plan')
  expect(screen.getByRole('heading', { name: '현재 적용 계획' })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: '시뮬레이션 돌려보기' }))
  expect(window.location.hash).toBe('#sim-intro')
})

const detailHash = monthDetailHash({
  scope: { userId: 'usr_reload', businessId: 'biz_reload', storeId: 'str_reload' },
  version: 18,
  month: '2026-08',
})

it('진단 별칭 경로를 새로 마운트해도 유효한 동결 월·버전 상세 선택을 보존한다', () => {
  window.history.replaceState(null, '', `/diagnosis${detailHash}`)
  const app = () => (
    <AppProviders>
      <App />
    </AppProviders>
  )
  const first = render(app())
  expect(window.location.hash).toBe(detailHash)
  expect(screen.getByRole('heading', { name: '2026-08 거래 내역' })).toBeInTheDocument()
  first.unmount()
  render(app())
  expect(window.location.hash).toBe(detailHash)
  expect(readMonthCursor(window.location.hash)).toEqual({
    scope: { userId: 'usr_reload', businessId: 'biz_reload', storeId: 'str_reload' },
    version: 18,
    month: '2026-08',
  })
  expect(screen.getByRole('heading', { name: '2026-08 거래 내역' })).toBeInTheDocument()
})

it.each([
  ['/diagnosis', '#first'],
  ['/diagnosis#month-detail?version=18&month=2026-08', '#first'],
  [`/diagnosis${detailHash.replace('2026-08', '2026-13')}`, '#first'],
  [`/me${detailHash}`, '#mypage'],
])('별칭 %s의 기본 화면과 잘못된 상세 선택 처리를 유지한다', (url, hash) => {
  window.history.replaceState(null, '', url)
  render(
    <AppProviders>
      <App />
    </AppProviders>,
  )
  expect(window.location.hash).toBe(hash)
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
