import { cleanup, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { renderPrototype } from '@/app/prototype/renderPrototype'
import userEvent from '@testing-library/user-event'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'
const monthly = Array.from({ length: 12 }, (_, i) => ({
  month: `${2026 + Math.floor((8 + i) / 12)}-${String(((8 + i) % 12) + 1).padStart(2, '0')}`,
  endingBalance: 1234500 + i * 10000,
  netCashFlow: 10000,
}))
afterEach(cleanup)
it('allows live movement and undo but requires saving before calculation', async () => {
  const save = vi.fn()
  renderPrototype(<prototypeWindow.SimPlace picked={['card_live']} spans={{card_live:[1,2]}}
    plans={{card_live:{starts:[1,5],len:2}}} live={{monthly,goals:monthly.map(m=>({month:m.month,targetBalance:0})),labels:{card_live:'광고'},locks:{},onSave:save}}
    onNext={vi.fn()} />)
  const first = screen.getByRole('button', {name:/광고 배치 1회차/})
  first.focus()
  await userEvent.keyboard('{ArrowRight}')
  expect(screen.getByRole('button',{name:/결과 보기/})).toBeDisabled()
  expect(screen.getByText(/변경 미반영/)).toBeVisible()
  await userEvent.click(screen.getByRole('button',{name:'지금 배치 저장'}))
  expect(save).toHaveBeenCalledWith(expect.objectContaining({span:{card_live:[2,3]}}))
  await userEvent.click(screen.getByRole('button',{name:'되돌리기'}))
  expect(screen.getByRole('button',{name:'지금 배치 저장'})).toBeDisabled()
})
it('retains original placement controls with actual money/months and disables unavailable edits', () => {
  renderPrototype(
    <prototypeWindow.SimPlace
      picked={['card_live']}
      spans={{ card_live: [1, 2] }}
      plans={{ card_live: { starts: [1], len: 2 } }}
      live={{
        monthly,
        goals: monthly.map((m) => ({ month: m.month, targetBalance: 1100000 })),
        labels: { card_live: '저장된 직원 채용' },
        locks: { card_live: true },
      }}
      onNext={vi.fn()}
    />,
  )
  expect(screen.getByText('AI 추천 배치')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '지금 배치 저장' })).toBeDisabled()
  expect(screen.getByRole('button', { name: /저장된 직원 채용 배치/ })).toBeDisabled()
  expect(screen.getByRole('button', { name: /저장된 직원 채용 배치/ })).toHaveAttribute(
    'draggable',
    'false',
  )
  expect(screen.getAllByText('2026-09').length).toBeGreaterThan(0)
  expect(screen.getAllByText('123.45').length).toBeGreaterThan(0)
  expect(screen.queryByText(/화면 확인용 예시예요/)).not.toBeInTheDocument()
  expect(screen.getByText(/일정 변경은 이전 단계/)).toBeInTheDocument()
})

it('combined 300/301 prevents effect-save from discarding an unsaved placement', async () => {
  const edit=vi.fn()
  renderPrototype(<prototypeWindow.SimPlace picked={['combined']} spans={{combined:[1,1]}} plans={{combined:{starts:[1],len:1}}}
    live={{monthly,labels:{combined:'동시 광고'},locks:{},onSave:vi.fn(),onEditEffects:edit}} onNext={vi.fn()} />)
  await userEvent.click(screen.getByRole('button',{name:/^동시 광고2026/}))
  expect(edit).toHaveBeenCalled();edit.mockClear()
  const target=screen.getByRole('button',{name:/동시 광고 배치 1회차/});target.focus();await userEvent.keyboard('{ArrowRight}')
  await userEvent.click(screen.getByRole('button',{name:/^동시 광고2026/}))
  expect(edit).not.toHaveBeenCalled()
  expect(screen.getByRole('button',{name:/^동시 광고2026/})).toBeDisabled()
})

it('requests the selected live recommendation without changing or saving placement', async () => {
 const recommend=vi.fn(),save=vi.fn()
 renderPrototype(<prototypeWindow.SimPlace picked={['card_live']} spans={{card_live:[1,1]}} plans={{card_live:{starts:[1],len:1}}}
 live={{monthly,labels:{card_live:'광고'},locks:{},onSave:save,onRecommend:recommend}} />)
 await userEvent.click(screen.getByRole('button',{name:/1년 매출이 가장 많아지게/}))
 expect(recommend).toHaveBeenCalledWith('MAX_REVENUE')
 expect(save).not.toHaveBeenCalled()
 const card=screen.getByRole('button',{name:/광고 배치 1회차/});card.focus();await userEvent.keyboard('{ArrowRight}')
 expect(screen.getByRole('button',{name:/1년 매출이 가장 많아지게/})).toBeDisabled()
})
