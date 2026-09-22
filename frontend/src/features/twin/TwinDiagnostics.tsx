import { useState } from 'react'
import { money, monthLabel, type Baseline } from './model'
import { useTwin } from './useTwin'
import { TwinNotice, TwinSection, TwinMoreLink } from './TwinReport'
import { DiagnosticSummary } from '@/features/diagnostic-summary/DiagnosticSummary'
import type { MonthCursor } from './monthSelection'
import styles from './twin.module.css'
import { MonthlyCashChart } from './MonthlyCashChart'

function DiagnosticReadState({ state }: { state: ReturnType<typeof useTwin> }) {
  if (state.error)
    return (
      <button className={styles.retry} onClick={state.refresh}>
        분석 다시 확인
      </button>
    )
  return <TwinNotice state={state} />
}

function DailyForecast({ baseline }: { baseline: Baseline }) {
  const rows = baseline.daily!
  const reserve = baseline.minimumReserveAmount
  const values = rows.map((r) => r.endingBalance)
  const low = Math.min(...values, reserve ?? Infinity)
  const high = Math.max(...values, reserve ?? -Infinity)
  const padding = Math.max(1, (high - low) * 0.1)
  const y = (value: number) => 176 - ((value - low + padding) / (high - low + 2 * padding)) * 176
  const x = (index: number) => 6 + index * (1168 / Math.max(1, rows.length - 1))
  const points = rows.map((r, i) => `${x(i)},${y(r.endingBalance)}`).join(' ')
  return (
    <div className={styles.section}>
      <p className={styles.note}>예상 잔액 · 최소 유지 잔액 {money(reserve)}</p>
      <svg
        viewBox="0 0 1180 176"
        width="100%"
        height="176"
        preserveAspectRatio="none"
        role="img"
        aria-label="향후 30일 예상 잔액과 최소 유지 잔액"
        style={{ overflow: 'visible' }}
      >
        {reserve != null && (
          <>
            <rect
              x="0"
              y={y(reserve)}
              width="1180"
              height={Math.max(0, 176 - y(reserve))}
              fill="#FDF1F0"
            />
          </>
        )}
        <polygon points={`6,176 ${points} 1174,176`} fill="var(--ivory-100)" />
        {reserve != null && (
          <line
            x1="0"
            x2="1180"
            y1={y(reserve)}
            y2={y(reserve)}
            stroke="#D92D20"
            strokeDasharray="5 4"
          />
        )}
        <polyline points={points} fill="none" stroke="var(--ink-900)" strokeWidth="2" />
        {rows.map((row, i) => (
          <circle key={row.date} cx={x(i)} cy={y(row.endingBalance)} r="2.4" fill="var(--ink-900)">
            <title>
              {row.date}: {money(row.endingBalance)}
            </title>
          </circle>
        ))}
      </svg>
      <p className={styles.note}>
        {rows[0]?.date} ~ {rows.at(-1)?.date}
      </p>
      {baseline.dailyRisk && (
        <p className={styles.note}>
          일별 최저 잔액 {money(baseline.dailyRisk.minimumBalance)} (
          {baseline.dailyRisk.minimumBalanceAt}) · 최초 목표 미달{' '}
          {baseline.dailyRisk.firstReserveBreachAt ?? '해당 없음'} · 최초 현금 부족{' '}
          {baseline.dailyRisk.firstCashGapAt ?? '해당 없음'}
        </p>
      )}
      <details>
        <summary>일별 상세 수치</summary>
        <div className={styles.scroll}>
          <table className={styles.table}>
            <thead>
              <tr>
                <th>날짜</th>
                <th>예상 유입</th>
                <th>예상 유출</th>
                <th>예상 잔액</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((row) => (
                <tr key={row.date}>
                  <td>{row.date}</td>
                  <td>{money(row.cashIn)}</td>
                  <td>{money(row.cashOut)}</td>
                  <td>{money(row.endingBalance)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </div>
  )
}

function CashRow({ rows }: { rows: [string, number | string | null | undefined, string][] }) {
  return (
    <div className={styles.cashRow}>
      {rows.map(([label, value, note], i) => (
        <div key={label} className={styles.metric}>
          <span className={styles.note}>{label}</span>
          <strong
            style={{
              color:
                i === 0 ? 'var(--money-in)' : i === 1 ? 'var(--money-out)' : 'var(--text-title)',
            }}
          >
            {typeof value === 'string' ? value : money(value)}
          </strong>
          <span className={styles.note}>{note}</span>
        </div>
      ))}
    </div>
  )
}
export function TwinDiagnosticSummary({ onFlow }: { onFlow: (month?: string) => void }) {
  const state = useTwin()
  const { twin } = state.data ?? {}
  const d = twin?.diagnostic
  const months = d?.analyzedMonths ?? []
  const total = (key: 'cashIn' | 'cashOut' | 'netCashFlow') =>
    months.length && months.every((month) => month[key] != null)
      ? months.reduce((sum, month) => sum + month[key]!, 0)
      : null
  if (!state.data || state.error) return <DiagnosticReadState state={state} />
  return (
    <>
      <div className={styles.insight}>
        <p className={styles.note}>
          {d?.analysisStart?.slice(0, 10) ?? '기간 확인 전'} ~{' '}
          {d?.analysisEnd?.slice(0, 10) ?? '확인 전'} 분석 요약
        </p>
        <h2>최근 1년 현금흐름 요약</h2>
        <p className={styles.note}>
          관측된 계좌 자료가 전체 가게 거래를 뜻하지는 않아요. 계산 가능 여부와 관측 품질을 함께
          확인해 주세요.
        </p>
      </div>
      <TwinSection
        title="분석 기간에 오간 돈"
        note={`분석 기간 ${d?.analysisStart?.slice(0, 10) ?? '확인 전'} ~ ${d?.analysisEnd?.slice(0, 10) ?? '확인 전'} · 관측된 계좌 자료가 전체 가게 거래를 뜻하지는 않아요.`}
        right={<TwinMoreLink onClick={() => onFlow()}>돈 흐름 보기</TwinMoreLink>}
      >
        <CashRow
          rows={[
            ['들어온 돈', total('cashIn'), '분석 기간 관측 합계'],
            ['나간 돈', total('cashOut'), '분석 기간 관측 합계'],
            ['남은 돈', total('netCashFlow'), '분석 기간 관측 순현금흐름'],
            ['확인된 잔액', d?.currentCashBalance, '분석 시점 계좌 관측 · 가용 현금과 달라요'],
          ]}
        />
      </TwinSection>
      <TwinSection
        title="달마다 들어온 돈"
        note="분석 기간에 확인된 월별 유입이에요. 평균은 금액을 확인한 달만 포함해요."
        right={<span className={styles.note}>단위: 만원</span>}
      >
        <MonthlyCashChart
          months={months}
          baseMonth={twin?.baseDate?.slice(0, 7)}
          onSelect={onFlow}
        />
      </TwinSection>
    </>
  )
}
export function TwinDiagnosticFlow({
  onDetail,
  initialMonth,
  onPlanned,
}: {
  onDetail?: (cursor: MonthCursor) => void
  initialMonth?: string
  /* 계좌에 아직 없는 확정 지출을 넣는 자리. 앞으로 나갈 돈을 보다가
     빠진 것을 발견하는 흐름이라 이 구획에 둔다 (S15P21A308-485). */
  onPlanned?: () => void
}) {
  const state = useTwin()
  const [selected, setSelected] = useState<string | undefined>(initialMonth)
  const d = state.data?.twin.diagnostic
  const months = d?.analyzedMonths ?? []
  const month = months.find((m) => m.month === selected) ?? months.at(-1)
  const daily = state.data?.baseline.daily
  if (!state.data || state.error) return <DiagnosticReadState state={state} />
  return (
    <>
      {month?.month && <DiagnosticSummary previewCharts={false} month={month.month} />}
      <TwinSection
        title="달마다 오간 돈 · 관측 자료"
        note="선택한 달에 확인된 계좌 거래를 보여드려요. 전체 가게 거래와는 범위가 다를 수 있어요."
      >
        <div className={styles.months}>
          {months.map((m) => (
            <button
              className={styles.month}
              key={m.month}
              aria-label={`${m.month} 선택`}
              onClick={() => setSelected(m.month)}
              aria-pressed={m === month}
            >
              {m.month ===
                new Date().toLocaleDateString('sv-SE', { timeZone: 'Asia/Seoul' }).slice(0, 7) && (
                <span className={styles.today}>오늘 · {monthLabel(m.month!)}</span>
              )}
              <span>{m.month ? monthLabel(m.month) : '월 확인 전'}</span>
              {money(m.netCashFlow)}
            </button>
          ))}
        </div>
      </TwinSection>
      <div className={styles.insight}>
        <p className={styles.note}>지금 마음 편히 쓸 수 있는 돈</p>
        <strong style={{ font: '700 44px/1.1 var(--font-num)' }}>{money(d?.availableCash)}</strong>
        <p className={styles.note}>
          확인된 잔액 {money(d?.currentCashBalance)} · 남은 고정비 {money(d?.remainingFixedCost)} ·
          세금 준비금 {money(d?.taxReserve)}. 잔액을 가용 현금으로 대신 표시하지 않아요.
        </p>
      </div>
      <CashRow
        rows={[
          [`${month?.month ?? '선택 월'} 들어온 돈`, month?.cashIn, '계좌 관측'],
          ['나간 돈', month?.cashOut, '계좌 관측'],
          ['남은 돈', month?.netCashFlow, '계좌 관측 순현금흐름'],
          [
            '평균보다',
            d ? '집계 미제공' : null,
            '완료된 달의 평균과 비교한 금액은 아직 제공되지 않아요.',
          ],
        ]}
      />
      <TwinSection
        title="앞으로 30일, 통장에 남는 돈"
        note={
          daily
            ? '같은 동결 입력으로 계산한 일별 예상이에요. 하루 안의 거래 순서나 최저 잔액을 보장하지 않아요.'
            : '일별 예상 잔액과 위험 판단을 위한 자료가 부족해요.'
        }
      >
        {daily ? (
          <DailyForecast baseline={state.data!.baseline} />
        ) : (
          <div className={styles.emptyChart}>
            <strong>자료 부족</strong>
          </div>
        )}
      </TwinSection>
      <div className={styles.columns}>
        <TwinSection
          title="앞으로 나갈 돈"
          right={<TwinMoreLink onClick={onPlanned}>＋ 예정 추가</TwinMoreLink>}
        >
          <p className={styles.note}>
            {daily
              ? `30일 일별 예상 유출을 위 표에서 확인할 수 있어요. 최소 유지 잔액 ${money(state.data?.baseline.minimumReserveAmount)}`
              : '확정 지급 일정의 완전성을 확인할 수 없어요.'}
          </p>
        </TwinSection>
        <TwinSection title="앞으로 들어올 돈">
          <p className={styles.note}>
            {daily
              ? '확인한 정산 조건을 반영한 예상 유입이며 실제 입금 확정을 뜻하지 않아요.'
              : '정산·입금 일정의 완전성을 확인할 수 없어요.'}
          </p>
        </TwinSection>
      </div>
      <TwinSection
        title="무엇에 쓰나요"
        note="분석 당시의 거래 내역을 확인할 수 있어요."
        right={
          <TwinMoreLink
            onClick={
              state.scope && state.data && month?.month && onDetail
                ? () =>
                    onDetail({
                      scope: state.scope!,
                      version: state.data!.twin.twinVersion!,
                      month: month.month!,
                    })
                : undefined
            }
          >
            자세히 확인하기
          </TwinMoreLink>
        }
      >
        <div className={styles.emptyChart}>
          <p className={styles.note}>
            선택한 달의 지출 분류별 집계는 아직 제공되지 않아요. 거래 내역에서 확인해 주세요.
          </p>
        </div>
      </TwinSection>
    </>
  )
}
