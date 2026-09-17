import { describe, expect, it } from 'vitest'
import {
	SIDE_RATE_BASIS,
	confirmRippleSide,
	isRippleConfirmed,
	rippleBlockers,
	rippleFingerprint,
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

describe('오프셋은 첫 실행 월 기준 상대 월이다 (card-effect.md §startOffsetMonths)', () => {
  it('화면의 절대 월을 첫 실행 기준으로 옮긴다', () => {
    const input = rippleFormInput('up', side({ from: 5, to: 7 }), true, 3)
    expect(input.startOffsetMonths).toBe('2')
    // 기간은 차이값이라 기준이 바뀌어도 같다.
    expect(input.durationMonths).toBe('3')
  })

  it('효과가 실행 월에 시작하면 0 이다 — 절대 인덱스를 그대로 보내지 않는다', () => {
    expect(rippleFormInput('up', side({ from: 3, to: 5 }), true, 3).startOffsetMonths).toBe('0')
  })

  it('확정 초안의 오프셋도 상대 월이다', () => {
    const result = confirmRippleSide('직원 채용', card({ anchorMonth: 2 }), 'up')
    expect(result.error).toBeUndefined()
    expect(result.draft?.startOffsetMonths).toBe(0)
    expect(result.draft?.durationMonths).toBe(6)
  })

  it('기준을 주지 않으면 0 으로 보고 절대 월을 그대로 쓴다', () => {
    expect(confirmRippleSide('직원 채용', card(), 'up').draft?.startOffsetMonths).toBe(2)
  })
})

describe('확정 지문 (BR-035 · FR-AI-004)', () => {
  it('값과 적용 구간을 함께 담는다 — 배치가 바뀌면 달라진다', () => {
    expect(rippleFingerprint(10, 2, 7)).toBe(rippleFingerprint(10, 2, 7))
    expect(rippleFingerprint(10, 2, 7)).not.toBe(rippleFingerprint(10, 3, 8))
    expect(rippleFingerprint(10, 2, 7)).not.toBe(rippleFingerprint(12, 2, 7))
  })

  it('지문이 지금 값·구간과 같을 때만 확정이다', () => {
    const mark = rippleFingerprint(10, 2, 7)
    expect(isRippleConfirmed(mark, 10, 2, 7)).toBe(true)
    // 비율을 고치면 풀린다.
    expect(isRippleConfirmed(mark, 12, 2, 7)).toBe(false)
    // 카드를 옮겨 적용 구간이 달라져도 풀린다.
    expect(isRippleConfirmed(mark, 10, 3, 8)).toBe(false)
  })

  it('지문이 없는 저장된 옛 초안은 미확정이다 — 안전한 쪽으로 떨어진다', () => {
    expect(isRippleConfirmed(undefined, 10, 2, 7)).toBe(false)
    expect(isRippleConfirmed(null, 10, 2, 7)).toBe(false)
    expect(isRippleConfirmed('', 10, 2, 7)).toBe(false)
  })
})
