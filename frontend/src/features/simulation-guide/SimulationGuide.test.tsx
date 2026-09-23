import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { SimulationGuide } from './SimulationGuide'
afterEach(() => {
  cleanup()
  vi.useRealTimers()
  vi.unstubAllGlobals()
})
it('automatically advances while preserving a single start action and unnumbered navigation', () => {
  vi.useFakeTimers()
  const start = vi.fn()
  render(<SimulationGuide onStart={start} />)
  expect(screen.getByText('SIMULATION GUIDE')).toBeInTheDocument()
  expect(screen.queryByText('YOUR NEXT MOVE')).not.toBeInTheDocument()
  expect(screen.queryByText(/STEP|\/ 5/)).not.toBeInTheDocument()
  expect(screen.queryByRole('navigation', { name: '사용법 단계' })).not.toBeInTheDocument()
  expect(screen.queryByText(/바로 시작하기/)).not.toBeInTheDocument()
  act(() => vi.advanceTimersByTime(5000))
  expect(screen.getByRole('heading', { name: /언제부터, 얼마나/ })).toBeInTheDocument()
  for (let i = 0; i < 3; i++) fireEvent.click(screen.getByRole('button', { name: '다음 안내' }))
  expect(screen.getByRole('heading', { name: /결과를 확인하고/ })).toBeInTheDocument()
  expect(start).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: /카드 고르러 가기/ }))
  expect(start).toHaveBeenCalledOnce()
})
it('continues on hover and resumes even when the play button has focus', () => {
  vi.useFakeTimers()
  render(<SimulationGuide />)
  fireEvent.mouseEnter(screen.getByLabelText('시뮬레이션 사용 가이드'))
  act(() => vi.advanceTimersByTime(5000))
  expect(screen.getByRole('heading', { name: /언제부터, 얼마나/ })).toBeInTheDocument()
  fireEvent.mouseLeave(screen.getByLabelText('시뮬레이션 사용 가이드'))
  fireEvent.click(screen.getByRole('button', { name: '자동 넘김 일시정지' }))
  act(() => vi.advanceTimersByTime(10000))
  expect(screen.getByRole('heading', { name: /언제부터, 얼마나/ })).toBeInTheDocument()
  fireEvent.focus(screen.getByRole('button', { name: '자동 넘김 재생' }))
  fireEvent.click(screen.getByRole('button', { name: '자동 넘김 재생' }))
  act(() => vi.advanceTimersByTime(5000))
  expect(screen.getByRole('heading', { name: /우리 가게에 맞는/ })).toBeInTheDocument()
})
it('review returns to editing without creating a plan', () => {
  const close = vi.fn(),
    start = vi.fn()
  render(<SimulationGuide review onClose={close} onStart={start} />)
  fireEvent.click(screen.getByRole('button', { name: /편집으로 돌아가기/ }))
  expect(close).toHaveBeenCalledOnce()
  expect(start).not.toHaveBeenCalled()
})

it('keeps manual navigation available when reduced motion disables automatic advance', () => {
  vi.useFakeTimers()
  vi.stubGlobal(
    'matchMedia',
    vi.fn(() => ({
      matches: true,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    })),
  )
  render(<SimulationGuide />)
  act(() => vi.advanceTimersByTime(15000))
  expect(screen.getByRole('heading', { name: /하고 싶은 일을/ })).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: '이전 안내' }))
  expect(screen.getByRole('heading', { name: /결과를 확인하고/ })).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: '다음 안내' }))
  expect(screen.getByRole('heading', { name: /하고 싶은 일을/ })).toBeInTheDocument()
})
it('pauses automatic advance while a guide control has keyboard focus', () => {
  vi.useFakeTimers()
  render(<SimulationGuide />)
  act(() => screen.getByRole('button', { name: '다음 안내' }).focus())
  act(() => vi.advanceTimersByTime(15000))
  expect(screen.getByRole('heading', { name: /하고 싶은 일을/ })).toBeInTheDocument()
  fireEvent.blur(screen.getByRole('button', { name: '다음 안내' }), { relatedTarget: null })
  act(() => vi.advanceTimersByTime(5000))
  expect(screen.getByRole('heading', { name: /언제부터, 얼마나/ })).toBeInTheDocument()
})
it('offers direct selection and explains the current automatic playback state', () => {
  vi.useFakeTimers()
  render(<SimulationGuide />)
  expect(screen.getByText('5초마다 다음 안내로 넘어가요.')).toBeVisible()
  fireEvent.click(screen.getByRole('button', { name: '결과 보기 안내로 이동' }))
  expect(screen.getByRole('heading', { name: /결과를 확인하고/ })).toBeVisible()
  expect(screen.getByRole('button', { name: '결과 보기 안내로 이동' })).toHaveAttribute(
    'aria-current',
    'true',
  )
  fireEvent.click(screen.getByRole('button', { name: '자동 넘김 일시정지' }))
  expect(screen.getByText('자동 넘김을 멈췄어요. 화살표로 천천히 살펴보세요.')).toBeVisible()
  act(() => vi.advanceTimersByTime(10000))
  expect(screen.getByRole('heading', { name: /결과를 확인하고/ })).toBeVisible()
})
