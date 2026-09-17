import { expect, it } from 'vitest'
import { checkedEditorPreview } from '../editorPreview'
const monthly = Array.from({ length: 12 }, (_, i) => ({
  month: `${2026 + Math.floor((9 + i) / 12)}-${String(((9 + i) % 12) + 1).padStart(2, '0')}`,
  endingBalance: 100,
  netCashFlow: -20,
}))
const reply = {
  resultKind: 'PREVIEW',
  previewStatus: 'READY',
  inputVersion: 2,
  scenarioVersion: 2,
  twinVersion: 3,
  monthly,
}
it('rejects stale or mismatched preview versions instead of plotting old values', () => {
  expect(checkedEditorPreview(reply, 2, 3).monthly[0]?.endingBalance).toBe(100)
  expect(() => checkedEditorPreview({ ...reply, previewStatus: 'STALE' }, 2, 3)).toThrow()
  expect(() => checkedEditorPreview({ ...reply, twinVersion: 4 }, 2, 3)).toThrow()
})
it('rejects incomplete or repeated monthly results', () => {
  expect(() => checkedEditorPreview({ ...reply, monthly: monthly.slice(1) }, 2, 3)).toThrow()
  expect(() =>
    checkedEditorPreview({ ...reply, monthly: monthly.map(() => monthly[0]) }, 2, 3),
  ).toThrow()
})
