import { describe, expect, it } from 'vitest'
import {
	SIDE_RATE_BASIS,
	confirmRippleSide,
	rippleBlockers,
	rippleFormInput,
	rippleUnit,
	type RippleCardInput,
	type RippleSideInput,
} from '../effectForm'

const side = (o: Partial<RippleSideInput> = {}): RippleSideInput => ({
	pct: 10,
	from: 2,
	to: 7,
	has: true,
	...o,
})

const card = (o: Partial<RippleCardInput> = {}): RippleCardInput => ({
	on: true,
	up: side(),
	down: side(),
	...o,
})

describe('나비효과 입력을 445 검증기 위에 올린다', () => {
	it('두 쪽 모두 비율 효과다 — 그래서 분모가 필수다', () => {
		expect(rippleUnit('up')).toBe('RATE')
		expect(rippleUnit('down')).toBe('RATE')
	})

	it('분모는 효과 종류로 갈린다 — 매출은 매출, 지출은 대상 운영비', () => {
		expect(SIDE_RATE_BASIS.up).toBe('BASELINE_REVENUE')
		expect(SIDE_RATE_BASIS.down).toBe('BASELINE_OPERATING_EXPENSE')
	})

	it('기간을 시작 달과 개월 수로 옮긴다', () => {
		const input = rippleFormInput('up', side({ from: 2, to: 7 }), true)
		expect(input.startOffsetMonths).toBe('2')
		expect(input.durationMonths).toBe('6')
	})

	it('확정 초안의 비율은 분수다 — 10% 는 0.1 이다', () => {
		const result = confirmRippleSide('직원 채용', card(), 'up')
		expect(result.error).toBeUndefined()
		expect(result.draft?.value).toBeCloseTo(0.1)
		expect(result.draft?.valueUnit).toBe('RATE')
		expect(result.draft?.rateBasis).toBe('BASELINE_REVENUE')
		expect(result.draft?.confirmedByUser).toBe(true)
	})

	it('지출 쪽을 매출 분모로 확정하지 않는다 (BR-034)', () => {
		const input = rippleFormInput('down', side(), true)
		expect(input.rateBasis).toBe('BASELINE_OPERATING_EXPENSE')
	})
})

describe('미입력과 0 을 구분한다', () => {
	it('미입력은 빈 문자열로 넘어가 검증기가 잡는다', () => {
		expect(rippleFormInput('up', side({ pct: null }), true).value).toBe('')
		expect(rippleFormInput('up', side({ pct: 0 }), true).value).toBe('0')
	})

	it('켠 카드의 미입력 효과가 실행을 막는다', () => {
		const blockers = rippleBlockers({ '직원 채용': card({ up: side({ pct: null }) }) })
		expect(blockers).toHaveLength(1)
		expect(blockers[0]!.side).toBe('up')
		expect(blockers[0]!.card).toBe('직원 채용')
	})

	it('0 으로 확정한 효과는 막지 않는다 — 적용할 효과가 없을 뿐이다', () => {
		expect(rippleBlockers({ '직원 채용': card({ up: side({ pct: 0, from: null, to: null }) }) })).toEqual([])
	})
})

describe('막지 않는 경우', () => {
	it('카드를 끄면 입력이 비어 있어도 막지 않는다 (FR-SCN-020)', () => {
		const off = card({ on: false, up: side({ pct: null }), down: side({ pct: null }) })
		expect(rippleBlockers({ '직원 채용': off })).toEqual([])
	})

	it('효과가 없는 쪽은 입력할 것이 없다', () => {
		const none = card({ up: side({ pct: null, has: false, from: null, to: null }) })
		expect(rippleBlockers({ '가격 인상': none })).toEqual([])
	})

	it('저장된 옛 초안처럼 쪽 정보가 없으면 막지 않는다', () => {
		expect(rippleBlockers({ '직원 채용': null })).toEqual([])
	})

	it('두 쪽이 모두 미입력이면 둘 다 보고한다', () => {
		const both = card({ up: side({ pct: null }), down: side({ pct: null }) })
		expect(rippleBlockers({ '직원 채용': both }).map((b) => b.side)).toEqual(['up', 'down'])
	})
})

describe('기간이 빠진 효과를 막는다 (FR-SCN-014)', () => {
	it('비율만 넣고 기간이 없으면 막는다', () => {
		const blockers = rippleBlockers({ '광고비 집행': card({ up: side({ from: null, to: null }) }) })
		expect(blockers).toHaveLength(1)
		expect(blockers[0]!.message).toContain('기간')
	})

	it('여러 카드의 차단 사유를 카드별로 모은다', () => {
		const blockers = rippleBlockers({
			'직원 채용': card({ up: side({ pct: null }) }),
			'광고비 집행': card(),
			'가격 인상': card({ down: side({ pct: null }) }),
		})
		expect(blockers.map((b) => [b.card, b.side])).toEqual([
			['직원 채용', 'up'],
			['가격 인상', 'down'],
		])
	})
})
