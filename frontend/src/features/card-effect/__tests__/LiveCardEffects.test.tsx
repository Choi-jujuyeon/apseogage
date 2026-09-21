import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, it, vi } from 'vitest'
import { LiveCardEffects } from '../LiveCardEffects'
import type { EditorCard } from '@/features/scenario-draft/scenarioEditorApi'
import * as api from '@/shared/api'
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
it('allows cash expense recommendations but keeps settlement delay disabled', async () => {
  const request = vi.spyOn(api, 'apiFetch').mockResolvedValue({
    status: 'AVAILABLE',
    context: { twinVersion: 1, dataAsOf: '2026-09-19' },
    suggestions: [
      {
        suggestionId: 'cost',
        title: '추가 포장비',
        reason: '포장 증가',
        effectType: 'RECURRING_EXPENSE',
        direction: 'INCREASE',
        rateBasis: null,
        sourceRefs: [],
        limitations: [],
      },
      {
        suggestionId: 'delay',
        title: '정산 지연',
        reason: '정산 일정',
        effectType: 'SETTLEMENT_DELAY',
        direction: 'INCREASE',
        rateBasis: null,
        sourceRefs: [],
        limitations: [],
      },
    ],
    limitations: [],
  })
  try {
    const user = userEvent.setup()
    render(
      <LiveCardEffects
        card={{ ...card, effects: [] }}
        months={['2026-10', '2026-11', '2026-12']}
        scope={{ businessId: 'b', storeId: 's' }}
        twinVersion={1}
        busy={false}
        onSave={vi.fn()}
        onClose={vi.fn()}
      />,
    )
    await user.click(screen.getByRole('button', { name: 'AI 추천 확인' }))
    await user.click(await screen.findByRole('button', { name: '추가 포장비 추가' }))
    expect(screen.getByLabelText('반복 지출 값 (원)')).toHaveValue('')
    expect(screen.getByLabelText('결제 방식')).toHaveValue('')
    expect(screen.queryByRole('option', { name: '분할 납부' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: '정산 지연 추가' })).toBeDisabled()
  } finally {
    request.mockRestore()
  }
})
it('adds a cash expense and requires payment confirmation before saving', async () => {
  const save = vi.fn().mockResolvedValue(false)
  const user = userEvent.setup()
  render(
    <LiveCardEffects
      card={{ ...card, effects: [] }}
      months={['2026-10', '2026-11', '2026-12']}
      scope={{ businessId: 'b', storeId: 's' }}
      twinVersion={1}
      busy={false}
      onSave={save}
      onClose={vi.fn()}
    />,
  )
  await user.click(screen.getByRole('button', { name: '일회성 지출 직접 추가' }))
  await user.type(screen.getByLabelText('일회성 지출 값 (원)'), '120000')
  await user.type(screen.getByLabelText('첫 실행 후 시작 (개월)'), '0')
  await user.type(screen.getByLabelText('적용 기간 (개월)'), '1')
  await user.click(screen.getByLabelText('값·방향·기준·기간 확인'))
  await user.click(screen.getByRole('button', { name: '계획에 적용' }))
  expect(save).not.toHaveBeenCalled()
  await user.selectOptions(screen.getByLabelText('결제 방식'), 'INSTALLMENT')
  await user.type(screen.getByLabelText('납부 기간 (개월)'), '3')
  await user.type(screen.getByLabelText('첫 달 납부 비율 (%)'), '20')
  expect(screen.getByLabelText('값·방향·기준·기간 확인')).not.toBeChecked()
  await user.click(screen.getByLabelText('값·방향·기준·기간 확인'))
  await user.click(screen.getByRole('button', { name: '계획에 적용' }))
  expect(save).toHaveBeenCalledWith([
    expect.objectContaining({
      value: 120000,
      paymentTerms: { mode: 'INSTALLMENT', installmentMonths: 3, upfrontRate: 0.2 },
    }),
  ])
  expect(screen.getByLabelText('납부 기간 (개월)')).toHaveValue('3')
  expect(screen.getByRole('button', { name: '종합 영향 요약' })).toBeDisabled()
})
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
