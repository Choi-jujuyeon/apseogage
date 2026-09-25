import { cleanup, screen, within } from '@testing-library/react'
import { useState } from 'react'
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
it('keeps the placement scaffold without inventing a schedule or balance when preview is unavailable', async () => {
  const edit = vi.fn()
  const save = vi.fn()
  const recommend = vi.fn()
  renderPrototype(<prototypeWindow.SimPlace picked={['card_live']} spans={{}} plans={{card_live:{starts:[],len:1}}}
    live={{monthly:[],months:monthly.map(row=>row.month),previewReady:false,scheduleReady:false,
      labels:{card_live:'확인할 광고'},locks:{},onSave:save,onRecommend:recommend,onEditEffects:edit}} />)
  expect(screen.getByText('달마다 통장에 남는 돈')).toBeVisible()
  expect(screen.getByText('아직 예상 잔액을 표시할 수 없어요')).toBeVisible()
  expect(screen.getByText('1년 배치')).toBeVisible()
  expect(screen.getByText('실행 월을 정해주세요')).toBeVisible()
  expect(screen.queryByRole('button',{name:/확인할 광고 배치/})).not.toBeInTheDocument()
  expect(screen.queryByText('월별 금액 표 보기')).not.toBeInTheDocument()
  expect(screen.getByRole('button',{name:/결과 보기/})).toBeDisabled()
  expect(screen.getByRole('button',{name:'지금 배치 저장'})).toBeDisabled()
  expect(screen.getByRole('button',{name:/지키기형.*추천 확인/})).toBeDisabled()
  await userEvent.click(screen.getByRole('button',{name:'확인할 광고 효과 편집'}))
  expect(edit).toHaveBeenCalledWith('card_live')
  expect(save).not.toHaveBeenCalled()
  expect(recommend).not.toHaveBeenCalled()
})
it('shows the arriving preview in the existing placement scaffold', async () => {
  function Harness() {
    const [ready,setReady] = useState(false)
    return <><button onClick={()=>setReady(true)}>계산 응답 도착</button>
      <prototypeWindow.SimPlace picked={['card_live']} spans={{card_live:[1,2]}} plans={{card_live:{starts:[1],len:2}}}
        live={{monthly:ready ? monthly : [],months:monthly.map(row=>row.month),previewReady:ready,scheduleReady:true,
          labels:{card_live:'확인할 광고'},locks:{}}} /></>
  }
  renderPrototype(<Harness />)
  expect(screen.getByText('아직 예상 잔액을 표시할 수 없어요')).toBeVisible()
  await userEvent.click(screen.getByRole('button',{name:'계산 응답 도착'}))
  expect(screen.queryByText('아직 예상 잔액을 표시할 수 없어요')).not.toBeInTheDocument()
  expect(within(screen.getByRole('region',{name:'월별 예상 잔액 그래프 스크롤'})).getByText('123.45')).toBeVisible()
  expect(screen.getByText('월별 금액 표 보기')).toBeVisible()
})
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

it('allows moving and saving scheduled cards before a calculated forecast exists', async () => {
  const save = vi.fn()
  renderPrototype(<prototypeWindow.SimPlace picked={['draft']} spans={{draft:[1,2]}}
    plans={{draft:{starts:[1],len:2}}} live={{monthly:[],months:monthly.map(m=>m.month),previewReady:false,scheduleReady:true,
      labels:{draft:'광고 초안'},locks:{},onSave:save}} />)
  const card=screen.getByRole('button',{name:/광고 초안 배치 1회차/})
  expect(card).toBeEnabled()
  card.focus()
  await userEvent.keyboard('{ArrowRight}')
  await userEvent.click(screen.getByRole('button',{name:'지금 배치 저장'}))
  expect(save).toHaveBeenCalledWith(expect.objectContaining({span:{draft:[2,3]}}))
  expect(screen.queryByText('월별 금액 표 보기')).not.toBeInTheDocument()
})
