import type { CSSProperties } from 'react'
import { manwon } from '@/features/twin/model'
import type { ChatAnswer } from './api'
import { useReducedMotion } from './chartKit'
import './chatVisuals.css'

export type Collect = NonNullable<ChatAnswer['collect']>
type SlotKey = 'WHAT' | 'AMOUNT' | 'START_MONTH' | 'DURATION'
type SlotState = 'filled' | 'asking' | 'engine' | 'optional' | 'empty'
interface Slot {
  key: SlotKey
  label: string
  state: SlotState
  value: string
}

const TOOL_LABEL: Record<Collect['tool'], string> = {
  WHAT_IF_SIMULATE: '가정 계산',
  WHAT_IF_BEST_START: '가장 좋은 시작 달 찾기',
  WHAT_IF_LIMIT: '한도 찾기',
}

function monthWords(month: string) {
  return `${month.slice(0, 4)}년 ${Number(month.slice(5, 7))}월`
}

/**
 * 모은 조건 네 칸. 값은 서버가 실은 것(사장님이 말한 값)만 적는다 — 화면이 짐작해 채우지 않는다.
 * 한도 찾기의 금액·시작 달 찾기의 시작 달은 엔진이 찾는 값이라 묻지 않는다.
 */
function collectSlots(collect: Collect): Slot[] {
  const missing = new Set(collect.missing ?? [])
  const pick = (key: SlotKey, filled: string | null): Pick<Slot, 'state' | 'value'> =>
    missing.has(key as Collect['missing'][number])
      ? { state: 'asking', value: '물어보는 중' }
      : filled != null
        ? { state: 'filled', value: filled }
        : { state: 'empty', value: '—' }
  return [
    { key: 'WHAT', label: '무엇', ...pick('WHAT', collect.title ?? null) },
    {
      key: 'AMOUNT',
      label: '금액',
      ...(collect.tool === 'WHAT_IF_LIMIT'
        ? { state: 'engine' as const, value: '엔진이 찾아요' }
        : pick('AMOUNT', collect.amount != null ? manwon(collect.amount) : null)),
    },
    {
      key: 'START_MONTH',
      label: '시작 달',
      ...(collect.tool === 'WHAT_IF_BEST_START'
        ? { state: 'engine' as const, value: '엔진이 비교해요' }
        : // 한도 찾기는 시작 달을 말하지 않으면 계산 기간 첫 달부터 본다(서버 가정 — 값은 싣지 않는다).
          collect.tool === 'WHAT_IF_LIMIT' && !collect.startMonth && !missing.has('START_MONTH')
          ? { state: 'optional' as const, value: '첫 달부터(선택)' }
          : pick('START_MONTH', collect.startMonth ? monthWords(collect.startMonth) : null)),
    },
    {
      key: 'DURATION',
      label: '기간',
      ...(collect.durationMonths != null
        ? { state: 'filled' as const, value: `${collect.durationMonths}개월` }
        : { state: 'optional' as const, value: '끝까지(선택)' }),
    },
  ]
}

const cellBase: CSSProperties = {
  display: 'flex',
  flexDirection: 'column',
  gap: 4,
  minWidth: 0,
  padding: '10px 12px',
  background: 'var(--white)',
}

/** 대화형 에이전트의 "모은 조건" 카드 (Spec 2026-09-27-chat-agent-and-area-insights 화면 3). */
export function CollectCard({ collect, previous }: { collect: Collect; previous?: Collect | null }) {
  const reduced = useReducedMotion()
  const slots = collectSlots(collect)
  const before = previous ? collectSlots(previous) : []
  const firstMissing = (collect.missing ?? [])[0] ?? null
  const done = (collect.missing ?? []).length === 0
  return (
    <section
      aria-label="모은 조건"
      data-testid="collect-card"
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: 8,
        padding: 12,
        background: 'var(--white)',
        border: '1px solid var(--line)',
        boxShadow: '0 1px 0 rgba(23,21,20,.04)',
      }}
    >
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8, flexWrap: 'wrap' }}>
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
          <span style={{ font: 'var(--fw-bold) 14px/1.3 var(--font-ui)', color: 'var(--text-title)' }}>
            모은 조건
          </span>
          <span
            style={{
              padding: '2px 8px',
              background: 'var(--ink-900)',
              color: 'var(--white)',
              font: 'var(--fw-bold) 11px/1.5 var(--font-ui)',
            }}
          >
            {TOOL_LABEL[collect.tool] ?? '가정 계산'}
          </span>
        </span>
        <span
          style={{
            font: 'var(--fw-bold) 12px/1.4 var(--font-ui)',
            color: done ? 'var(--success-text)' : 'var(--text-muted)',
          }}
        >
          {done ? '조건이 다 모였어요 · 저장하지 않고 계산했어요' : '조건을 모으는 중이에요'}
        </span>
      </div>
      <div
        role="list"
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(4, minmax(0, 1fr))',
          gap: 1,
          background: 'var(--line)',
          border: '1px solid var(--line)',
        }}
      >
        {slots.map((slot) => {
          const first = slot.state === 'asking' && slot.key === firstMissing
          const fresh =
            slot.state === 'filled' && before.find((b) => b.key === slot.key)?.state !== 'filled'
          const animate = fresh && !reduced
          return (
            <div
              key={slot.key}
              role="listitem"
              data-slot={slot.key}
              data-state={slot.state}
              data-first={first ? 'true' : undefined}
              aria-current={first ? 'step' : undefined}
              className={animate ? 'lfc-slot-in' : undefined}
              style={{
                ...cellBase,
                boxShadow: first ? 'inset 0 0 0 2px var(--brand)' : undefined,
                background: first ? 'var(--brand-bg)' : 'var(--white)',
              }}
            >
              <span
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 6,
                  font: 'var(--fw-bold) 11px/1.3 var(--font-ui)',
                  color: 'var(--text-muted)',
                }}
              >
                <span
                  aria-hidden="true"
                  className={animate ? 'lfc-check' : slot.state === 'asking' && first && !reduced ? 'lfc-pulse' : undefined}
                  style={{
                    width: 16,
                    height: 16,
                    borderRadius: 8,
                    display: 'inline-flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    font: '800 10px/1 var(--font-ui)',
                    background:
                      slot.state === 'filled'
                        ? 'var(--success-text)'
                        : slot.state === 'asking'
                          ? first
                            ? 'var(--brand)'
                            : 'var(--ink-200)'
                          : slot.state === 'engine'
                            ? 'var(--info-text)'
                            : 'var(--ink-200)',
                    color: 'var(--white)',
                  }}
                >
                  {slot.state === 'filled' ? '✓' : slot.state === 'engine' ? '⚙' : slot.state === 'asking' ? '?' : ''}
                </span>
                {slot.label}
              </span>
              <span
                style={{
                  font: `${slot.state === 'filled' ? 800 : 600} 15px/1.35 var(--font-ui)`,
                  color:
                    slot.state === 'filled'
                      ? 'var(--text-title)'
                      : first
                        ? 'var(--brand-deep)'
                        : slot.state === 'engine'
                          ? 'var(--info-text)'
                          : 'var(--text-muted)',
                  overflowWrap: 'anywhere',
                  fontVariantNumeric: 'tabular-nums',
                }}
              >
                {slot.value}
              </span>
            </div>
          )
        })}
      </div>
    </section>
  )
}
