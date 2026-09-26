import type { CSSProperties } from 'react'
import { manwon, monthLabel } from '@/features/twin/model'
import type { WhatIfChartData } from './whatIf'

const W = 600
const H = 180
const PAD_X = 12
const PAD_Y = 16
const BEST = '#1f7a4d'
const WORST = '#e8442c'
const OTHER = '#c9c3bb'
const small: CSSProperties = {
  font: 'var(--fw-regular) 11px/1.6 var(--font-ui)',
  color: 'var(--text-muted)',
}

/**
 * 시작 달별 가장 적은 월말 잔액 막대 (Spec 2026-09-26-chat-explore-tools §A).
 *
 * 좌표만 계산한다. 막대 값은 서버 Engine 이 시작 달마다 계산한 값이고, 화면은 그중 가장 큰 막대와
 * 가장 작은 막대에 색을 칠할 뿐이다(동점이면 이른 달 — 서버와 같은 규칙). 금액을 새로 만들지 않는다.
 */
export function StartMonthChart({ chart }: { chart: WhatIfChartData }) {
  const values = chart.series[0]!.values
  const reserve = Number.isSafeInteger(chart.reserve) ? (chart.reserve as number) : null
  const bounds = values.concat(reserve == null ? [] : [reserve], [0])
  const min = Math.min(...bounds)
  const max = Math.max(...bounds)
  const pad = (max - min) * 0.08 || 1_000_000
  const hi = max + pad
  const lo = min - pad
  const slot = (W - PAD_X * 2) / values.length
  const y = (v: number) => PAD_Y + ((hi - v) / (hi - lo)) * (H - PAD_Y * 2)
  const best = values.indexOf(Math.max(...values))
  const worst = values.indexOf(Math.min(...values))
  const single = values.length === 1
  return (
    <figure
      style={{
        margin: 0,
        padding: '12px 14px 10px',
        background: 'var(--white)',
        border: '1px solid var(--line)',
        display: 'flex',
        flexDirection: 'column',
        gap: 6,
      }}
    >
      <figcaption style={{ ...small, color: 'var(--text-title)', fontWeight: 700 }}>
        {chart.series[0]!.label} (만원)
      </figcaption>
      <svg
        viewBox={`0 0 ${W} ${H}`}
        width="100%"
        role="img"
        aria-label="시작 달별 가장 적은 월말 잔액 비교"
        style={{ display: 'block' }}
      >
        <line x1={0} x2={W} y1={y(0)} y2={y(0)} stroke="#d6d2cb" strokeWidth={1} />
        {values.map((v, i) => (
          <rect
            key={chart.months[i]}
            data-month={chart.months[i]}
            data-rank={i === best ? 'BEST' : !single && i === worst ? 'WORST' : undefined}
            x={PAD_X + i * slot + slot * 0.15}
            width={slot * 0.7}
            y={Math.min(y(v), y(0))}
            height={Math.max(1, Math.abs(y(v) - y(0)))}
            fill={i === best ? BEST : !single && i === worst ? WORST : OTHER}
          />
        ))}
        {reserve != null && (
          <line
            data-series="RESERVE"
            x1={0}
            x2={W}
            y1={y(reserve)}
            y2={y(reserve)}
            stroke="#87817a"
            strokeWidth={1}
            strokeDasharray="4 4"
          />
        )}
      </svg>
      <div style={{ display: 'flex', ...small }}>
        {chart.months.map((m) => (
          <span key={m} style={{ flex: 1, textAlign: 'center' }}>
            {monthLabel(m)}
          </span>
        ))}
      </div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px 14px', ...small }}>
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
          <span aria-hidden="true" style={{ width: 10, height: 10, background: BEST }} />
          가장 여유 있는 시작 달 {monthLabel(chart.months[best]!)} · {manwon(values[best])}
        </span>
        {!single && (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
            <span aria-hidden="true" style={{ width: 10, height: 10, background: WORST }} />
            가장 빠듯한 시작 달 {monthLabel(chart.months[worst]!)} · {manwon(values[worst])}
          </span>
        )}
        {reserve != null && (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
            <span aria-hidden="true" style={{ width: 16, borderTop: '1px dashed #87817a' }} />
            최소 유지 잔액 {manwon(reserve)}
          </span>
        )}
      </div>
    </figure>
  )
}
