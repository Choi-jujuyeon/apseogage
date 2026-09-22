import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { SimulationGuide } from './SimulationGuide'

afterEach(cleanup)

it('다섯 단계를 직접 탐색한 뒤 시작하며 안내 탐색은 초안을 만들지 않는다', () => {
  const start = vi.fn()
  render(<SimulationGuide onStart={start} />)
  expect(screen.getByRole('button', { name: '이전 안내' })).toBeDisabled()
  fireEvent.click(screen.getByRole('button', { name: '다음 안내' }))
  expect(screen.getByRole('heading', { name: /언제부터, 얼마나/ })).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: /05 결과 보기/ }))
  expect(screen.getByRole('button', { name: '다음 안내' })).toBeDisabled()
  expect(start).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: /카드 고르러 가기/ }))
  expect(start).toHaveBeenCalledOnce()
})

it('편집 중 다시 보기는 계획 시작 대신 편집으로 돌아간다', () => {
  const close = vi.fn()
  const start = vi.fn()
  render(<SimulationGuide review onClose={close} onStart={start} />)
  expect(screen.queryByRole('button', { name: /카드 고르러 가기/ })).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: /편집으로 돌아가기/ }))
  expect(close).toHaveBeenCalledOnce()
  expect(start).not.toHaveBeenCalled()
})
