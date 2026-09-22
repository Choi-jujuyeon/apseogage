import { TwinCalculationState } from './TwinReport'
import { cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { TwinPlanGate } from './TwinPlanEntry'
import { useTwin } from './useTwin'
vi.mock('./useTwin', () => ({ useTwin: vi.fn() }))
afterEach(cleanup)
it.each([{ loading: true }, { error: new Error('network') }, {}])(
  'does not call an unresolved analysis context missing financial data: %j',
  (patch) => {
    vi.mocked(useTwin).mockReturnValue({
      simulationReady: false,
      refresh: vi.fn(),
      ...patch,
    } as unknown as ReturnType<typeof useTwin>)
    render(
      <TwinPlanGate>
        <div>계획</div>
      </TwinPlanGate>,
    )
    expect(screen.queryByText(/자료 부족/)).not.toBeInTheDocument()
  },
)
it('keeps the usable plan instead of a preparation screen', () => {
  vi.mocked(useTwin).mockReturnValue({ simulationReady: true } as ReturnType<typeof useTwin>)
  render(
    <TwinPlanGate>
      <div>실제 계획</div>
    </TwinPlanGate>,
  )
  expect(screen.getByText('실제 계획')).toBeInTheDocument()
})

it.each([true, false])('keeps test or unknown provenance visible while technical details are collapsed: %s', (testDataBased) => {
  const state = { data: { twin: { availability: 'INCOMPLETE' }, baseline: {
    forecastBasis: { dataProvenance: { testDataBased, kinds: ['UNKNOWN'] } }
  } } } as unknown as ReturnType<typeof useTwin>
  render(<TwinCalculationState state={state} />)
  expect(screen.getByText(testDataBased ? '테스트 자료 기반' : '출처 미확인 자료')).toBeVisible()
  expect(screen.getByText('계산 상태·자료 범위').closest('details')).not.toHaveAttribute('open')
})
