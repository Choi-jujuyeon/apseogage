import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, it, vi } from 'vitest'
import { LiveCardEffects } from '../LiveCardEffects'
import type { EditorCard } from '@/features/scenario-draft/scenarioEditorApi'
const card = {
  cardId: 'card-1',
  title: '광고 A',
  executionMonths: ['2026-10'],
  scheduleMode: 'USER_SELECTED',
  effects: [
    {
      effectId: 'e1',
      effectRole: 'BUTTERFLY',
      effectType: 'REVENUE_RATE_CHANGE',
      enabled: true,
      inputMode: 'DIRECT',
      value: 0.1,
      valueUnit: 'RATE',
      direction: 'INCREASE',
      rateBasis: 'BASELINE_REVENUE',
      periodAnchor: 'FIRST_EXECUTION',
      startOffsetMonths: 0,
      durationMonths: 2,
      confirmedByUser: true,
    },
  ],
} as unknown as EditorCard
it('requires confirmation after editing, persists values and keeps failed input open', async () => {
  const save = vi.fn().mockResolvedValue(false)
  const user = userEvent.setup()
  render(
    <LiveCardEffects
      card={card}
      months={['2026-10', '2026-11', '2026-12']}
      scope={{ businessId: 'b', storeId: 's' }}
      twinVersion={1}
      busy={false}
      onSave={save}
      onClose={vi.fn()}
    />,
  )
  const input = screen.getByLabelText('매출 변화 값 (%)')
  await user.clear(input)
  await user.type(input, '12')
  await user.click(screen.getByRole('button', { name: '계획에 적용' }))
  expect(save).not.toHaveBeenCalled()
  await user.click(screen.getByLabelText('값·방향·기준·기간 확인'))
  await user.click(screen.getByRole('button', { name: '계획에 적용' }))
  expect(save).toHaveBeenCalledWith([
    expect.objectContaining({ effectId: 'e1', value: 0.12, confirmedByUser: true }),
  ])
  expect(input).toHaveValue('12')
  expect(screen.getByRole('dialog')).toBeInTheDocument()
})
