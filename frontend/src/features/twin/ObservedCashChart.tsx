import { useState } from 'react'
import type { ObservedCashDay } from './cashflowData'
import { money } from './model'
import styles from './twin.module.css'

export function ObservedCashChart({ rows, month }: { rows: ObservedCashDay[]; month: string }) {
  const [selected, setSelected] = useState<string | null>(null)
  if (!rows.length) return null
  const low = rows.reduce((a, b) => (b.cumulative < a.cumulative ? b : a))
  const min = Math.min(0, ...rows.map((r) => r.cumulative))
  const max = Math.max(0, ...rows.map((r) => r.cumulative))
  const padding = Math.max(1, (max - min) * 0.15)
  const x = (i: number) => 8 + i * (1164 / Math.max(1, rows.length - 1))
  const y = (value: number) => 176 - ((value - min + padding) / (max - min + 2 * padding)) * 176
  const points = rows.map((r, i) => `${x(i)},${y(r.cumulative)}`).join(' ')
  const active = rows.find((r) => r.date === selected) ?? rows.at(-1)!
  return (
    <div className={styles.observedChart}>
      <div className={styles.chartLegend}>
        <span>
          <i />
          선택 월 누적 현금흐름
        </span>
        <span>월초부터 들어온 돈 − 나간 돈</span>
      </div>
      <svg
        viewBox="0 0 1180 176"
        width="100%"
        height="176"
        preserveAspectRatio="none"
        role="img"
        aria-label={`${month} 일별 누적 현금흐름`}
      >
        <polygon points={`8,${y(0)} ${points} 1172,${y(0)}`} fill="var(--ivory-100)" />
        <line x1="0" x2="1180" y1={y(0)} y2={y(0)} stroke="var(--ink-300)" strokeDasharray="5 4" />
        <polyline points={points} fill="none" stroke="var(--ink-900)" strokeWidth="2" />
        {rows.map((r, i) => (
          <circle
            key={r.date}
            cx={x(i)}
            cy={y(r.cumulative)}
            r={r === low ? 5 : 2.4}
            fill={r === low ? 'var(--brand)' : 'var(--ink-900)'}
          >
            <title>
              {r.date}: {money(r.cumulative)}
            </title>
          </circle>
        ))}
      </svg>
      <div className={styles.dayNavigation} aria-label={`${month} 날짜 선택`}>
        {rows.map((r) => (
          <button
            key={r.date}
            onClick={() => setSelected(r.date)}
            aria-pressed={active.date === r.date}
          >
            {Number(r.date.slice(8))}
          </button>
        ))}
      </div>
      <div className={styles.daySummary}>
        <strong>
          {Number(active.date.slice(5, 7))}월 {Number(active.date.slice(8))}일
        </strong>
        <span>
          들어온 돈 <b>{money(active.cashIn)}</b>
        </span>
        <span>
          나간 돈 <b>{money(active.cashOut)}</b>
        </span>
        <span>
          누적 <b>{money(active.cumulative)}</b>
        </span>
      </div>
      <p className={styles.note}>
        관측된 거래만 합산한 흐름으로, 통장 잔액과는 달라요. 가장 적게 남은 날 {low.date} ·{' '}
        {money(low.cumulative)}
      </p>
    </div>
  )
}
