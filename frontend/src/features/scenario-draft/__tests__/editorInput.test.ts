import { expect, it } from 'vitest'
import { cardCreateInput, timelineInput } from '../editorInput'
it('refuses absent amounts or unresolved action definitions rather than using example defaults', () => {
  expect(() =>
    cardCreateInput(
      {
        presetId: 'p',
        title: '고용',
        kind: 'DECISION',
        directInputSchema: {
          effectType: 'RECURRING_EXPENSE',
          valueUnit: 'KRW',
          direction: 'INCREASE',
        },
      } as never,
      undefined,
    ),
  ).toThrow()
})
it('uses exact confirmed dated months and preserves operating policy during timeline save', () => {
  const draft = {
    scenarioVersion: 4,
    cards: [{ cardId: 'card_1', locked: true }],
    operatingPolicy: {
      profileType: 'KEEP_RESERVE',
      reserveRatio: 0.25,
      basis: 'MONTHLY_OUTFLOW',
      targetMetric: 'ENDING_BALANCE',
      policyVersion: 'v1',
    },
  }
  const result = timelineInput(draft as never, ['2026-10', '2026-11'], {
    card_1: { starts: [1], len: 1 },
  })
  expect(result.moves).toEqual([
    {
      cardId: 'card_1',
      scheduleMode: 'USER_SELECTED',
      executionMonths: ['2026-11'],
      allowedMonths: [],
      runDurationMonths: 1,
    },
  ])
  expect(result.operatingPolicy).toEqual(draft.operatingPolicy)
  expect(() =>
    timelineInput(draft as never, ['10월'], { card_1: { starts: [0], len: 1 } }),
  ).toThrow()
})
it('uses the canonical persisted operating policy and preserves existing policy metadata', async () => {
  const { operatingPolicyInput } = await import('../editorInput')
  expect(operatingPolicyInput(null, 'KEEP_RESERVE', 30)).toEqual({
    profileType: 'KEEP_RESERVE',
    reserveRatio: 0.3,
    basis: 'BASELINE_REVENUE',
    targetMetric: 'MONTH_END_CASH_BALANCE',
    policyVersion: 'V6_20260908',
  })
  expect(operatingPolicyInput(null, 'MAX_REVENUE', 30).reserveRatio).toBeNull()
  expect(() => operatingPolicyInput(null, 'KEEP_RESERVE', 95)).toThrow()
})

it('rejects display labels instead of silently selecting another policy', async () => {
  const { operatingPolicyInput } = await import('../editorInput')
  expect(() => operatingPolicyInput(null, '지키기형', 30)).toThrow()
})

it('persists only explicit delegation and preserves repeated execution months and allowed range',()=>{
 const d={scenarioVersion:4,cards:[{cardId:'card_1',locked:false}],operatingPolicy:null}
 const r=timelineInput(d as never,['2026-09','2026-10','2026-11','2026-12'],{card_1:{starts:[0,2],len:1}}, {card_1:true},{card_1:[0,1,2,3]})
 expect(r.moves[0]).toMatchObject({scheduleMode:'AUTO_PLACED',executionMonths:['2026-09','2026-11'],allowedMonths:['2026-09','2026-10','2026-11','2026-12']})
 expect(()=>timelineInput(d as never,['2026-09','2026-10'],{card_1:{starts:[0],len:1}},{card_1:true},{card_1:[]})).toThrow()
 expect(()=>timelineInput({...d,cards:[{cardId:'card_1',locked:true}]} as never,['2026-09','2026-10'],{card_1:{starts:[0],len:1}},{card_1:true},{card_1:[1]})).toThrow()
})
