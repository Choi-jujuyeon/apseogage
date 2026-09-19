import { expect, it } from 'vitest'
import { effectInputs, storedEffects, storedEffectBands } from '../storedEffects'
import type { EditorCard } from '@/features/scenario-draft/scenarioEditorApi'
const card = {
  executionMonths: ['2026-10'],
  effects: [
    {
      effectId: 'e1',
      effectRole: 'BUTTERFLY',
      effectType: 'EXPENSE_RATE_CHANGE',
      valueUnit: 'RATE',
      value: 0.1,
      enabled: true,
      inputMode: 'DIRECT',
      direction: 'INCREASE',
      rateBasis: 'BASELINE_OPERATING_EXPENSE',
      periodAnchor: 'FIRST_EXECUTION',
      startOffsetMonths: 0,
      durationMonths: 2,
      confirmedByUser: true,
      source: 'USER_INPUT',
      scope: { type: 'STORE', referenceKey: null },
      changeCause: 'COST_CHANGE',
    },
  ],
} as unknown as EditorCard
const months = ['2026-10', '2026-11', '2026-12']
it('round trips IDs, period, denominator and zero without dropping other metadata', () => {
  const inputs = effectInputs(card.effects)
  inputs[0] = { ...inputs[0]!, value: '0', confirmed: true }
  expect(storedEffects(card, inputs, months)[0]).toMatchObject({ ...card.effects[0], value: 0 })
})
it('rejects blank active inputs, unconfirmed edits and out of period values', () => {
  const inputs = effectInputs(card.effects)
  for (const patch of [
    { value: '' },
    { confirmed: false },
    { durationMonths: '4' },
    { value: '61' },
    { rateBasis: 'BASELINE_REVENUE' },
  ])
    expect(() => storedEffects(card, [{ ...inputs[0]!, ...patch }], months)).toThrow()
})
it('keeps disabled values and IDs rather than deleting the effect', () => {
  expect(
    storedEffects(card, [{ ...effectInputs(card.effects)[0]!, enabled: false }], months)[0],
  ).toMatchObject({ effectId: 'e1', enabled: false, value: 0.1 })
})

it('shows confirmed zero-rate periods but omits disabled effects', () => {
  expect(storedEffectBands({...card,effects:[{...card.effects[0]!,value:0}]},months)).toEqual([expect.objectContaining({from:0,to:1,label:'지출 0% 증가'})])
  expect(storedEffectBands({...card,effects:[{...card.effects[0]!,enabled:false}]},months)).toEqual([])
})