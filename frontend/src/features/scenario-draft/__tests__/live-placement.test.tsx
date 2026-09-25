import { cleanup, fireEvent, screen, within } from '@testing-library/react'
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
afterEach(() => { cleanup(); vi.restoreAllMocks() })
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
  expect(within(screen.getByRole('region',{name:'월별 예상 잔액 그래프 스크롤'})).getByText('123')).toBeVisible()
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
  expect(screen.getByRole('button', { name: /저장된 직원 채용 배치/ })).not.toHaveAttribute('draggable')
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

/* Spec docs/specs/2026-09-25-live-placement-pointer-drag-and-lanes.md — pointer 드래그 · 카드별 줄 · 표시 정리.
   jsdom 은 레이아웃이 없으므로 레인 폭을 stub 한다 (1200px → 한 칸 100px). */
const laneWidth = (width: number) =>
  vi.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockReturnValue({
    width, height: 30, top: 0, left: 0, right: width, bottom: 30, x: 0, y: 0, toJSON: () => ({}),
  } as DOMRect)
const pointerDrag = (el: HTMLElement, from: number, to: number) => {
  fireEvent.pointerDown(el, { button: 0, pointerId: 1, clientX: from })
  fireEvent.pointerMove(el, { pointerId: 1, clientX: to })
  fireEvent.pointerUp(el, { pointerId: 1, clientX: to })
}
function ThreeCards({ edit = vi.fn(), live = {} }: { edit?: () => void; live?: Record<string, unknown> }) {
  return <prototypeWindow.SimPlace picked={['a', 'b', 'c']} spans={{ a: [0, 0], b: [4, 4], c: [5, 8] }}
    plans={{ a: { starts: [0], len: 1 }, b: { starts: [4], len: 1 }, c: { starts: [5], len: 4 } }}
    live={{ monthly, labels: { a: '커피', b: '인테리어', c: '직원' }, locks: {}, onSave: vi.fn(), onEditEffects: edit, ...live }} />
}
const card = (name: string) => screen.getByRole('button', { name: new RegExp(name + ' 배치 1회차') })

it('moves a live card by pointer drag once, and undo restores it in one step', async () => {
  laneWidth(1200)
  renderPrototype(<ThreeCards />)
  pointerDrag(card('커피'), 10, 210)
  expect(card('커피')).toHaveAccessibleName(/2026-11–2026-11/)
  expect(screen.getByRole('button', { name: '지금 배치 저장' })).toBeEnabled()
  await userEvent.click(screen.getByRole('button', { name: '되돌리기' }))
  expect(card('커피')).toHaveAccessibleName(/2026-09–2026-09/)
  expect(screen.getByRole('button', { name: '지금 배치 저장' })).toBeDisabled()
})
it('treats a press under 4px as a click that opens the effect editor, and ignores the click after a drag', () => {
  laneWidth(1200)
  const edit = vi.fn()
  renderPrototype(<ThreeCards edit={edit} />)
  pointerDrag(card('커피'), 10, 13)
  fireEvent.click(card('커피'))
  expect(edit).toHaveBeenCalledWith('a')
  expect(card('커피')).toHaveAccessibleName(/2026-09/)
  edit.mockClear()
  pointerDrag(card('커피'), 10, 210)
  fireEvent.click(card('커피'))
  expect(edit).not.toHaveBeenCalled()
})
it('does not move locked, non-editable, cancelled, or unmeasurable drags', () => {
  laneWidth(1200)
  const { unmount } = renderPrototype(<ThreeCards live={{ locks: { a: true } }} />)
  pointerDrag(card('커피'), 10, 210)
  expect(card('커피')).toHaveAccessibleName(/2026-09–2026-09/)
  unmount()
  const busy = renderPrototype(<ThreeCards live={{ busy: true }} />)
  pointerDrag(card('커피'), 10, 210)
  expect(card('커피')).toHaveAccessibleName(/2026-09–2026-09/)
  busy.unmount()
  const cancelled = renderPrototype(<ThreeCards />)
  fireEvent.pointerDown(card('커피'), { button: 0, pointerId: 1, clientX: 10 })
  fireEvent.pointerMove(card('커피'), { pointerId: 1, clientX: 210 })
  fireEvent.pointerCancel(card('커피'), { pointerId: 1 })
  expect(card('커피')).toHaveAccessibleName(/2026-09–2026-09/)
  expect(screen.getByRole('button', { name: '지금 배치 저장' })).toBeDisabled()
  cancelled.unmount()
  laneWidth(0)
  renderPrototype(<ThreeCards />)
  pointerDrag(card('커피'), 10, 210)
  expect(card('커피')).toHaveAccessibleName(/2026-09–2026-09/)
})
it('clamps a drag to the last start month that keeps the run inside the year', () => {
  laneWidth(1200)
  renderPrototype(<ThreeCards />)
  pointerDrag(card('직원'), 10, 910)
  expect(card('직원')).toHaveAccessibleName(/2027-05–2027-08/)
  expect(card('직원')).not.toHaveAttribute('draggable')
})
it('gives each live card its own row with its effect band and connector, while the demo keeps packed rows', () => {
  const { unmount } = renderPrototype(<ThreeCards live={{ effectBands: { a: [{ id: 'x', from: 3, to: 5, label: '매출 13% 증가' }] } }} />)
  const buttons = ['커피', '인테리어', '직원'].map(card)
  expect(new Set(buttons.map((b) => b.parentElement)).size).toBe(3)
  const band = screen.getByRole('button', { name: /커피 나비효과, 매출 13% 증가, 2026-12부터 2027-02까지/ })
  expect(band).toHaveTextContent('매출 13% 증가')
  expect(band.parentElement).toBe(buttons[0]!.parentElement)
  const connectors = Array.from(band.parentElement!.querySelectorAll<HTMLElement>('[aria-hidden="true"]'))
  expect(connectors.some((el) => /^calc\(4\.16/.test(el.style.left))).toBe(true)
  unmount()
  renderPrototype(<prototypeWindow.SimPlace picked={['a', 'b', 'c']} spans={{ a: [0, 0], b: [4, 4], c: [5, 8] }}
    plans={{ a: { starts: [0], len: 1 }, b: { starts: [4], len: 1 }, c: { starts: [5], len: 4 } }} />)
  const demo = ['a', 'b', 'c'].map(card)
  expect(new Set(demo.map((b) => b.parentElement)).size).toBe(1)
})
it('rounds graph labels to whole 만원 and shows month labels instead of YYYY-MM', () => {
  const rows = monthly.map((row, i) => (i === 0 ? { ...row, endingBalance: 9652860 } : row))
  renderPrototype(<prototypeWindow.SimPlace picked={['c', 'd']} spans={{ c: [5, 8], d: [3, 4] }}
    plans={{ c: { starts: [5], len: 4 }, d: { starts: [3], len: 2 } }}
    live={{ monthly: rows, labels: { c: '직원', d: '광고' }, locks: {}, onSave: vi.fn() }} />)
  const graph = within(screen.getByRole('region', { name: '월별 예상 잔액 그래프 스크롤' }))
  expect(graph.getByText('965')).toBeVisible()
  expect(graph.queryByText('965.286')).not.toBeInTheDocument()
  expect(graph.getByText('2026년 9월')).toBeVisible()
  expect(graph.getByText('10월')).toBeVisible()
  expect(graph.getByText('2027년 1월')).toBeVisible()
  const timeline = within(screen.getByRole('region', { name: '1년 배치 스크롤' }))
  expect(timeline.getByText('2026년 9월')).toBeVisible()
  expect(timeline.getByText('2027년 1월')).toBeVisible()
  expect(screen.getByText('2027년 2월–5월 · 4개월')).toBeVisible()
  expect(screen.getByText('2026년 12월–2027년 1월 · 2개월')).toBeVisible()
})
