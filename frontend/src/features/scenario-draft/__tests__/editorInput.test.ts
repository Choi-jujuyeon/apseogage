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
it('uses the V8 shared-ratio policy for both profiles (FR-SCN-027 · BR-046)', async () => {
  const { operatingPolicyInput } = await import('../editorInput')
  expect(operatingPolicyInput('KEEP_RESERVE', 30)).toEqual({
    profileType: 'KEEP_RESERVE',
    reserveRatio: 0.3,
    basis: 'BASELINE_NET_CASHFLOW',
    targetMetric: 'MONTH_NET_CASHFLOW',
    policyVersion: 'V8_20260924',
  })
  // V8 은 최고 매출형도 비율을 받는다 — null 을 남기지 않는다.
  expect(operatingPolicyInput('MAX_REVENUE', 30)).toEqual({
    profileType: 'MAX_REVENUE',
    reserveRatio: 0.3,
    basis: 'BASELINE_NET_CASHFLOW',
    targetMetric: 'MONTH_NET_CASHFLOW',
    policyVersion: 'V8_20260924',
  })
  expect(() => operatingPolicyInput('KEEP_RESERVE', 95)).toThrow()
  expect(() => operatingPolicyInput('MAX_REVENUE', 95)).toThrow()
})

it('rejects display labels instead of silently selecting another policy', async () => {
  const { operatingPolicyInput } = await import('../editorInput')
  expect(() => operatingPolicyInput('지키기형', 30)).toThrow()
})

it('persists only explicit delegation and preserves repeated execution months and allowed range',()=>{
 const d={scenarioVersion:4,cards:[{cardId:'card_1',locked:false}],operatingPolicy:null}
 const r=timelineInput(d as never,['2026-09','2026-10','2026-11','2026-12'],{card_1:{starts:[0,2],len:1}}, {card_1:true},{card_1:[0,1,2,3]})
 expect(r.moves[0]).toMatchObject({scheduleMode:'AUTO_PLACED',executionMonths:['2026-09','2026-11'],allowedMonths:['2026-09','2026-10','2026-11','2026-12']})
 expect(()=>timelineInput(d as never,['2026-09','2026-10'],{card_1:{starts:[0],len:1}},{card_1:true},{card_1:[]})).toThrow()
 expect(()=>timelineInput({...d,cards:[{cardId:'card_1',locked:true}]} as never,['2026-09','2026-10'],{card_1:{starts:[0],len:1}},{card_1:true},{card_1:[1]})).toThrow()
})
