import type { CSSProperties } from 'react'
import { manwon, monthLabel } from '@/features/twin/model'
import type { WhatIfChartData } from './whatIf'

const W = 600
const H = 180
const PAD_X = 12
const PAD_Y = 16
const COLORS: Record<string, string> = { BASELINE: '#171514', PLAN: '#e8442c', PLAN_AT_LIMIT: '#e8442c' }
const small: CSSProperties = {
  font: 'var(--fw-regular) 11px/1.6 var(--font-ui)',
  color: 'var(--text-muted)',
}

/**
 * 가정 계산의 월말 잔액 두 선 (Spec 2026-09-26 §E).
 *
 * 좌표만 계산한다. 모든 값은 서버 Engine 이 계산했다 — 화면은 금액을 다시 만들지 않는다.
 */
export function WhatIfChart({
  chart,
  startMonth,
}: {
  chart: WhatIfChartData
  startMonth?: string | null
}) {
  const reserve = Number.isSafeInteger(chart.reserve) ? (chart.reserve as number) : null
  const values = chart.series.flatMap((s) => s.values).concat(reserve == null ? [] : [reserve])
  const min = Math.min(...values)
  const max = Math.max(...values)
  const pad = (max - min) * 0.08 || 1_000_000
  const hi = max + pad
  const lo = min - pad
  const x = (i: number) => PAD_X + (i * (W - PAD_X * 2)) / (chart.months.length - 1)
  const y = (v: number) => PAD_Y + ((hi - v) / (hi - lo)) * (H - PAD_Y * 2)
  const line = (vals: number[]) => vals.map((v, i) => `${i ? 'L' : 'M'}${x(i)},${y(v)}`).join(' ')
  // 한도 찾기(AMOUNT_LIMIT)는 찾은 한도 금액의 선이 계획 선이다 (Spec 2026-09-26-chat-explore-tools §B).
  const limit = chart.kind === 'AMOUNT_LIMIT'
  const plan = chart.series.find((s) => s.key === (limit ? 'PLAN_AT_LIMIT' : 'PLAN'))
  // "가장 낮은 달"은 계획을 시작한 달부터 고른다 — 문장 지표와 같은 달 (Spec 2026-09-26-chat-demo-polish-2 3).
  // 시작 달이 없거나 그래프 안에 없으면 전체에서 고른다.
  const from = Math.max(
    0,
    startMonth ? chart.months.findIndex((m) => m >= startMonth.slice(0, 7)) : 0,
  )
  const tail = plan ? plan.values.slice(from) : []
  const lowest = plan ? Math.min(...tail) : null
  const lowIndex = plan && lowest != null ? from + tail.indexOf(lowest) : -1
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
        {limit ? '찾은 한도 금액으로 쓸 때의 월말 잔액 (만원)' : '월말 잔액 (만원)'}
      </figcaption>
      <svg
        viewBox={`0 0 ${W} ${H}`}
        width="100%"
        role="img"
        aria-label={
          limit ? '월별 월말 잔액 · 지금 그대로와 찾은 한도 금액 비교' : '월별 월말 잔액 · 지금 그대로와 이 계획 비교'
        }
        style={{ display: 'block' }}
      >
        {lo <= 0 && hi >= 0 && (
          <line x1={0} x2={W} y1={y(0)} y2={y(0)} stroke="#d6d2cb" strokeWidth={1} />
        )}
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
        {chart.series.map((s) => (
          <path
            key={s.key}
            data-series={s.key}
            d={line(s.values)}
            fill="none"
            stroke={COLORS[s.key] ?? '#87817a'}
            strokeWidth={s.key === plan?.key ? 2.5 : 1.5}
            strokeDasharray={s.key === 'BASELINE' ? '6 4' : undefined}
            strokeLinejoin="round"
          />
        ))}
        {lowIndex >= 0 && lowest != null && (
          <circle cx={x(lowIndex)} cy={y(lowest)} r={4} fill={COLORS.PLAN} />
        )}
      </svg>
      <div style={{ display: 'flex', justifyContent: 'space-between', ...small }}>
        <span>{monthLabel(chart.months[0]!)}</span>
        <span>{monthLabel(chart.months[chart.months.length - 1]!)}</span>
      </div>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px 14px', ...small }}>
        {chart.series.map((s) => (
          <span key={s.key} style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
            <span
              aria-hidden="true"
              style={{
                width: 16,
                borderTop: `2px ${s.key === 'BASELINE' ? 'dashed' : 'solid'} ${COLORS[s.key] ?? '#87817a'}`,
              }}
            />
            {s.label} · 마지막 달 {manwon(s.values[s.values.length - 1])}
          </span>
        ))}
        {reserve != null && (
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
            <span aria-hidden="true" style={{ width: 16, borderTop: '1px dashed #87817a' }} />
            최소 유지 잔액 {manwon(reserve)}
          </span>
        )}
        {lowIndex >= 0 && lowest != null && (
          <span>
            {limit ? '한도 금액일 때' : '이 계획의'} 가장 낮은 달 {monthLabel(chart.months[lowIndex]!)}{' '}
            {manwon(lowest)}
          </span>
        )}
      </div>
    </figure>
  )
}
