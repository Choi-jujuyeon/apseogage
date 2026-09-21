import { describe, expect, expectTypeOf, it } from 'vitest'
import type { components } from '@/shared/api/schema'
import { decodeTwinResponse, decimal, percent, percentageText, stringifyExact } from './decimal'
import { createDraft, draftPayload, type ApprovedAssumptions } from './assumptions'

describe('approved decimal transport', () => {
  it('requires explicit treatment and occurrence when frozen held-card evidence replaces a cost', () => {
    const draft = createDraft('2026-09-16')
    draft.payments = [{ id: 'pay_1', category: 'OTHER', amount: '30000', dueDate: '2026-09-20', state: 'PENDING', heldCardEvidenceKey: 'hce_abc' }]
    expect(() => draftPayload(draft)).toThrow(/처리 방식/)
    draft.payments[0]!.heldCardPaymentTreatment = 'REPLACES_COST_OCCURRENCE'
    expect(() => draftPayload(draft)).toThrow(/운영 비용/)
  })
  it('generated approval contract accepts explicit null without weakening required fields', () => {
    type Schemas = components['schemas']
    expectTypeOf<Schemas['TwinBaselineAssumptions']['taxReserveAmount']>().toEqualTypeOf<
      number | null | undefined
    >()
    expectTypeOf<Schemas['TwinApprovedRevenue']['monthlyGrowthRate']>().toEqualTypeOf<
      number | null | undefined
    >()
    expectTypeOf<Schemas['TwinApprovedRevenue']['currentDay']>().toEqualTypeOf<
      Schemas['TwinCurrentDayApproval'] | null | undefined
    >()
    expectTypeOf<Schemas['TwinApprovedCost']['amount']>().toEqualTypeOf<number | null | undefined>()
    expectTypeOf<Schemas['TwinApprovedCost']['rate']>().toEqualTypeOf<number | null | undefined>()
    expectTypeOf<Schemas['TwinApprovedCost']['replacesRecurringPatternId']>().toEqualTypeOf<
      string | null | undefined
    >()
    expectTypeOf<Schemas['TwinApprovedPayment']['replacesSourceKey']>().toEqualTypeOf<
      string | null | undefined
    >()
    expectTypeOf<Schemas['TwinBaselineAssumptions']['schemaVersion']>().toEqualTypeOf<number>()
    expectTypeOf<Schemas['TwinCurrentDayApproval']['remainingRevenue']>().toEqualTypeOf<number>()
    expectTypeOf<Schemas['TwinApprovedPayment']['amount']>().toEqualTypeOf<number>()
  })
  it.each([
    ['-99.99999999999999999', '-0.9999999999999999999'],
    ['100', '1'],
    ['0', '0'],
  ])('accepts growth boundary percent %s without binary-number rounding', (input, expected) => {
    const draft = createDraft('2026-09-16')
    draft.growth = input
    expect(stringifyExact(draftPayload(draft).baselineAssumptions.revenue.monthlyGrowthRate)).toBe(
      expected,
    )
  })
  it.each(['-100', '-100.00000000000000001', '100.00000000000000001'])(
    'rejects growth outside its exact open lower / closed upper bound: percent %s',
    (input) => {
      const draft = createDraft('2026-09-16')
      draft.growth = input
      expect(() => draftPayload(draft)).toThrow('허용 범위')
    },
  )
  it.each(['share', 'feeRate'] as const)(
    'rejects exact out-of-range receipt %s while accepting 0 and 100',
    (field) => {
      const draft = createDraft('2026-09-16')
      draft.receipts = [{ id: 'receipt', share: '100', feeRate: '0', delayDays: '0' }]
      for (const invalid of ['100.00000000000000001', '-0.00000000000000001']) {
        draft.receipts[0]![field] = invalid
        expect(() => draftPayload(draft)).toThrow('허용 범위')
      }
      for (const valid of ['0', '100']) {
        draft.receipts[0]![field] = valid
        expect(() => draftPayload(draft)).not.toThrow()
      }
    },
  )
  it('preserves a saved valid rate just above minus one through reopening and resaving', async () => {
    const saved = draftPayload(createDraft('2026-09-16')).baselineAssumptions
    const body = JSON.stringify({ assumptions: saved }).replace(
      '"monthlyGrowthRate":null',
      '"monthlyGrowthRate":-0.9999999999999999999',
    )
    const decoded = (await decodeTwinResponse(new Response(body))) as {
      assumptions: ApprovedAssumptions
    }
    const draft = createDraft('2026-09-16', decoded.assumptions)
    expect(draft.growth).toBe('-99.99999999999999999')
    expect(stringifyExact(draftPayload(draft))).toContain(
      '"monthlyGrowthRate":-0.9999999999999999999',
    )
  })
  it('shifts percent digits exactly and distinguishes empty from zero', () => {
    expect(stringifyExact({ rate: percent('12.3') })).toBe('{"rate":0.123}')
    expect(stringifyExact({ rate: percent('0') })).toBe('{"rate":0}')
    expect(() => percent('')).toThrow()
    expect(() => percent('1.123456789012345678901234567890123456789')).toThrow(/정밀도/)
  })
  it('round trips real HTTP numeric text through percent editing without precision loss', async () => {
    const decoded = (await decodeTwinResponse(
      new Response(
        '{"assumptions":{"revenue":{"monthlyGrowthRate":0.1234567890123456789,"seasonality":{"1":1.1234567890123456789}},"costs":[{"rate":0.123,"amount":2000}]},"twinVersion":19}',
      ),
    )) as any
    expect(decoded.twinVersion).toBe(19)
    expect(decoded.assumptions.costs[0].amount).toBe(2000)
    const text = percentageText(decoded.assumptions.revenue.monthlyGrowthRate)
    expect(text).toBe('12.34567890123456789')
    expect(
      stringifyExact({ rate: percent(text), season: decoded.assumptions.revenue.seasonality['1'] }),
    ).toBe('{"rate":0.1234567890123456789,"season":1.1234567890123456789}')
    expect(stringifyExact({ decimal: decimal('1e-19'), label: 'n0.123' })).toBe(
      '{"decimal":0.0000000000000000001,"label":"n0.123"}',
    )
  })
})
