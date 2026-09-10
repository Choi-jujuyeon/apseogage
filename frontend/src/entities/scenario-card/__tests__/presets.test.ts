import { describe, expect, it } from 'vitest'
import { CARD_CATEGORIES, CARD_PRESETS, findCardPreset, listCardPresets } from '../presets'

const ids = new Set(CARD_PRESETS.map((p) => p.presetId))

describe('CARD_PRESETS — 프로토타입 26장', () => {
  it('26장, 6개 카테고리 분포가 프로토타입과 같다', () => {
    expect(CARD_PRESETS).toHaveLength(26)
    expect(CARD_CATEGORIES.map((c) => listCardPresets(c.code).length)).toEqual([5, 5, 5, 4, 3, 4])
  })

  it('presetId 는 유일하고 카테고리 코드는 정의된 것만 쓴다', () => {
    expect(ids.size).toBe(CARD_PRESETS.length)
    const codes = new Set(CARD_CATEGORIES.map((c) => c.code))
    for (const p of CARD_PRESETS) expect(codes.has(p.category)).toBe(true)
  })

  it('CARD-01 검증 항목 — 모든 프리셋에 directInputSchema·scheduleSchema 와 1개 이상의 effectSchema', () => {
    for (const p of CARD_PRESETS) {
      expect(p.directInputSchema).toBeDefined()
      expect(p.scheduleSchema).toBeDefined()
      expect(p.effectSchemas.length).toBeGreaterThan(0)
    }
  })

  it('금액 defaultValue 는 전부 null 이다 — 예시 금액을 확정값으로 채우지 않는다', () => {
    for (const p of CARD_PRESETS) expect(p.directInputSchema.defaultValue).toBeNull()
  })

  it('예시 금액과 DIRECT 효과는 정수 원 절댓값이고 부호가 없다 (v6 §7)', () => {
    for (const p of CARD_PRESETS) {
      const example = p.directInputSchema.exampleValueWon
      if (example !== null) {
        expect(Number.isInteger(example)).toBe(true)
        expect(example).toBeGreaterThanOrEqual(0)
        expect(p.directInputSchema.direction).not.toBeNull()
      }
      for (const e of p.effectSchemas) {
        if (e.kind === 'DIRECT') {
          expect(e.valueWon).not.toBeNull()
          expect(e.valueWon!).toBeGreaterThanOrEqual(0)
          expect(e.direction).not.toBeNull()
        }
        if (e.kind === 'RATE') {
          expect(e.ratePercent).not.toBeNull()
          expect(e.ratePercent!).toBeGreaterThanOrEqual(0)
          expect(e.direction).not.toBeNull()
        }
      }
    }
  })

  it('related · conflict 는 실재하는 presetId 만 가리키고 자기 자신을 가리키지 않는다', () => {
    for (const p of CARD_PRESETS) {
      for (const ref of [...p.relatedPresetIds, ...p.conflictPresetIds]) {
        expect(ids.has(ref), `${p.presetId} → ${ref}`).toBe(true)
        expect(ref).not.toBe(p.presetId)
      }
    }
  })

  it('TIMES_PER_YEAR 만 timesPerYear 를 갖는다', () => {
    for (const p of CARD_PRESETS) {
      const s = p.scheduleSchema
      if (s.kind === 'TIMES_PER_YEAR') expect(s.timesPerYear).toBeGreaterThan(0)
      else expect(s.timesPerYear).toBeNull()
      expect(s.unitLabel.length).toBeGreaterThan(0)
    }
  })

  it('금액을 요구하지 않는 프리셋은 입력을 강요하지 않는다 — 정산 지연', () => {
    const p = findCardPreset('settlement-delay')!
    expect(p.directInputSchema.required).toBe(false)
    expect(p.directInputSchema.exampleValueWon).toBeNull()
    expect(p.directInputSchema.direction).toBeNull()
  })

  it('한 번에 나가는 돈을 매월로 표시하지 않는다 — 총액·매월·회차 구분 (Jira 처리·예외)', () => {
    for (const id of [
      'buy-coffee-machine',
      'interior-renovation',
      'expand-store',
      'bulk-purchase',
      'repay-loan',
    ]) {
      expect(findCardPreset(id)!.scheduleSchema.kind, id).toBe('ONE_TIME')
    }
    expect(findCardPreset('sudden-expense')!.scheduleSchema).toEqual({
      kind: 'TIMES_PER_YEAR',
      timesPerYear: 2,
      unitLabel: '1년에 평균 2회',
    })
    expect(findCardPreset('hire-staff')!.scheduleSchema.kind).toBe('MONTHLY')
  })

  it('프로토타입 표기와 나비효과가 어긋난 카드는 contractNote 로 남긴다', () => {
    expect(findCardPreset('renegotiate-rent')!.contractNote).not.toBeNull()
    expect(findCardPreset('tidy-insurance-tax')!.contractNote).not.toBeNull()
  })
})

describe('findCardPreset · listCardPresets', () => {
  it('이름이 아니라 presetId 로 찾는다', () => {
    expect(findCardPreset('hire-staff')?.title).toBe('직원 채용')
    expect(findCardPreset('직원 채용')).toBeUndefined()
  })

  it('null 은 전체, 코드는 해당 카테고리만 돌려주고 원본을 노출하지 않는다', () => {
    const all = listCardPresets(null)
    expect(all).toHaveLength(26)
    expect(all).not.toBe(CARD_PRESETS)
    expect(listCardPresets('SUPPLY').every((p) => p.category === 'SUPPLY')).toBe(true)
  })
})
