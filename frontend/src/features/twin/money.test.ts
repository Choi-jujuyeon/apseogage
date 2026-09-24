import { expect, it } from 'vitest'
import { manwon, money } from './model'

it('formats won amounts in 만원 with rounding and keeps sub-만원 amounts in 원', () => {
  expect(manwon(15_300_000)).toBe('1,530만원')
  expect(manwon(2_000_000)).toBe('200만원')
  expect(manwon(1_623_750)).toBe('162만원')
  expect(manwon(366_250)).toBe('37만원')
  expect(manwon(-8_660_000)).toBe('-866만원')
  // 1만원 미만은 0만원으로 뭉개지 않는다.
  expect(manwon(5_000)).toBe('5,000원')
  expect(manwon(-4_999)).toBe('-4,999원')
  expect(manwon(0)).toBe('0만원')
  expect(manwon(null)).toBe('자료 부족')
  expect(manwon(undefined)).toBe('자료 부족')
  expect(money(10_000)).toBe('10,000원')
})
