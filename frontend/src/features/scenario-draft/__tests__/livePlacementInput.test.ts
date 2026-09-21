import { expect, it } from 'vitest'
import { placementChanges } from '../livePlacementInput'
import type { EditorScenario } from '../scenarioEditorApi'

const months = Array.from({ length: 12 }, (_, i) => `2026-${String(i + 1).padStart(2, '0')}`)
const draft = { cards: [{cardId:'a', title:'광고 A', status:'READY', locked:false, executionMonths:['2026-02','2026-06'], runDurationMonths:2, scheduleMode:'USER_SELECTED', allowedMonths:[], effects:[]}, {cardId:'b', title:'광고 B', status:'READY', locked:true, executionMonths:['2026-02'], runDurationMonths:1}] } as unknown as EditorScenario
it('moves every occurrence by the same delta without changing another card or effects', () => {
  expect(placementChanges(draft, months, {span:{a:[2,3], b:[1,1]},locks:{a:false,b:true}})).toEqual([{cardId:'a', body:{locked:false,scheduleMode:'USER_SELECTED',executionMonths:['2026-03','2026-07'],allowedMonths:[],runDurationMonths:2}}])
})
it('does not write an unchanged layout', () => {
  expect(placementChanges(draft, months, {span:{a:[1,2],b:[1,1]},locks:{a:false,b:true}})).toEqual([])
})
it('rejects moving a still locked card and clipping late occurrences', () => {
  expect(() => placementChanges(draft,months,{span:{a:[1,2],b:[2,2]},locks:{b:true}})).toThrow()
  expect(() => placementChanges(draft,months,{span:{a:[8,9],b:[1,1]},locks:{b:true}})).toThrow()
})
it('supports explicitly unlocking and moving a card together', () => {
  expect(placementChanges(draft,months,{span:{a:[1,2],b:[2,2]},locks:{a:false,b:false}})[0]?.body).toMatchObject({locked:false,executionMonths:['2026-03']})
})
