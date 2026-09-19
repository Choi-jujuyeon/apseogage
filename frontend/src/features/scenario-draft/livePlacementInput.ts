import { timelineInput } from './editorInput'
import type { EditorScenario } from './scenarioEditorApi'

export type PlacementLayout = { span: Record<string, [number, number]>; locks: Record<string, boolean> }

/** Translate the prototype's first-run drag into complete, non-clipped execution months. */
export function placementChanges(draft: EditorScenario, months: string[], layout: PlacementLayout) {
  return draft.cards.filter(card => card.status !== 'INACTIVE').flatMap(card => {
    const span = layout.span[card.cardId]
    const starts = card.executionMonths.map(month => months.indexOf(month)).sort((a,b) => a-b)
    if (!span || !starts.length || starts.some(start => start < 0) || !card.runDurationMonths ||
      span[1] - span[0] + 1 !== card.runDurationMonths) throw Error('저장된 실행 월과 기간을 확인해 주세요.')
    const delta = span[0] - starts[0]!
    const locked = layout.locks[card.cardId] ?? false
    if (delta && card.locked && locked) throw Error('고정을 해제한 뒤 실행 월을 옮겨 주세요.')
    if (!delta && locked === card.locked) return []
    if (!delta) return [{cardId:card.cardId, body:{locked}}]
    const move = timelineInput(draft, months, {[card.cardId]: {starts:starts.map(start => start + delta), len:card.runDurationMonths}}).moves[0]!
    const {cardId, ...schedule} = move
    return [{cardId, body:{...schedule, locked}}]
  })
}
