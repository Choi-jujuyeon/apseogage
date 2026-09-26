import { describe, expect, it } from 'vitest'
import { baselineSentence, metricLabel, ratioRuleSentence, sourceValue } from '../model'
describe('anomaly source values', () => {
  it('renders ratios and days using their source units', () => {
    expect(sourceValue(0.34, 'RATIO')).toBe('+34%')
    expect(sourceValue(2, 'DAYS')).toBe('2일')
    expect(sourceValue(85000, 'KRW')).toBe('85,000원')
    expect(metricLabel('MATERIAL_COST_RATIO')).toBe('재료비 비중')
    expect(metricLabel('SETTLEMENT_DELAY_DAYS')).toBe('정산 지연')
  })
  it('turns detector windows into sentences and never echoes an unknown code', () => {
    expect(baselineSentence('RECENT_4W_SAME_WEEKDAY', 4)).toBe('최근 4주 같은 요일 4번과 비교했어요.')
    expect(baselineSentence('PREVIOUS_28D_CATEGORY', 6)).toBe('직전 28일 같은 분류 지출 6번과 비교했어요.')
    expect(baselineSentence('PREVIOUS_28D_MERCHANT', 12)).toBe('직전 28일 같은 거래처 출금 12번의 중앙값과 비교했어요.')
    expect(baselineSentence('PREVIOUS_COMPLETE_MONTH', 2)).toBe('지난달과 비교했어요.')
    expect(baselineSentence('SOMETHING_NEW', 5)).toBe('평소 값 5번과 비교했어요.')
    expect(baselineSentence('SOMETHING_NEW', undefined)).toBeNull()
  })
  it('states ratio rules by direction and leaves unknown directions to the caller', () => {
    expect(ratioRuleSentence('LESS_THAN_OR_EQUAL', -0.15)).toBe('평소보다 15% 이상 줄면 알려드려요')
    expect(ratioRuleSentence('GREATER_THAN_OR_EQUAL', 0.05)).toBe('평소보다 5% 이상 늘면 알려드려요')
    expect(ratioRuleSentence('LESS_THAN_OR_EQUAL', 0.15)).toBeNull()
  })
})
