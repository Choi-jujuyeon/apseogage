import { describe, expect, it } from 'vitest'
import { metricLabel, sourceValue } from '../model'
describe('anomaly source values', () => {
  it('renders ratios and days using their source units', () => {
    expect(sourceValue(0.34, 'RATIO')).toBe('+34%')
    expect(sourceValue(2, 'DAYS')).toBe('2일')
    expect(sourceValue(85000, 'KRW')).toBe('85,000원')
    expect(metricLabel('MATERIAL_COST_RATIO')).toBe('재료비 비중')
    expect(metricLabel('SETTLEMENT_DELAY_DAYS')).toBe('정산 지연')
  })
})
