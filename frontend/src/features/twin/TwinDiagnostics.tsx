import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { money, monthLabel, type Baseline } from './model'
import { useTwin } from './useTwin'
import { TwinNotice, TwinSection, TwinMoreLink } from './TwinReport'
import { DiagnosticSummary } from '@/features/diagnostic-summary/DiagnosticSummary'
import type { MonthCursor } from './monthSelection'
import styles from './twin.module.css'
import { MonthlyCashChart } from './MonthlyCashChart'
import { averageDifference, loadMonthCashflow } from './cashflowData'
import { ObservedCashChart } from './ObservedCashChart'
import { DiagnosticCostChart } from './DiagnosticCostChart'
import { TwinAssumptionsDialog } from './TwinAssumptionsDialog'
import { categoryLabels, type TransactionCategory } from '@/features/transaction-review/model'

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
        <p className={styles.period}>
          {d?.analysisStart?.slice(0, 10) ?? '기간 확인 전'} ~{' '}
          {d?.analysisEnd?.slice(0, 10) ?? '확인 전'}
        </p>
        <h2>최근 1년 현금흐름 요약</h2>
        <p className={styles.note}>
          관측된 계좌 자료가 전체 가게 거래를 뜻하지는 않아요. 계산 가능 여부와 관측 품질을 함께
          확인해 주세요.
        </p>
      </div>
      <TwinSection right={<TwinMoreLink onClick={() => onFlow()}>돈 흐름 보기</TwinMoreLink>}>
        <CashRow
          rows={[
            ['들어온 돈', total('cashIn'), '분석 기간 관측 합계'],
            ['나간 돈', total('cashOut'), '분석 기간 관측 합계'],
            ['남은 돈', total('netCashFlow'), '분석 기간 관측 순현금흐름'],
            ['확인된 잔액', d?.currentCashBalance, '분석 시점 계좌 관측 · 가용 현금과 달라요'],
          ]}
        />
      </TwinSection>
      <TwinSection title="달마다 들어온 돈" right={<span className={styles.note}>단위: 만원</span>}>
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
  const [editing, setEditing] = useState(false)
  const d = state.data?.twin.diagnostic
  const months = d?.analyzedMonths ?? []
  const month = months.find((m) => m.month === selected) ?? months.at(-1)
  const daily = state.data?.baseline.daily
  const costs = useQuery({
    queryKey: [
      'flow-month-cashflow',
      state.scope?.userId,
      state.scope?.businessId,
      state.scope?.storeId,
      state.data?.twin.twinVersion,
      month?.month,
    ],
    queryFn: ({ signal }) =>
      loadMonthCashflow(state.scope!, state.data!.twin.twinVersion!, month!.month!, signal),
    enabled: !!state.scope && !!state.data && !!month?.month,
    retry: false,
  })
  if (!state.data || state.error) return <DiagnosticReadState state={state} />
  if (!month?.month)
    return (
      <p className={styles.note}>
        조회할 월별 거래가 아직 없어요.{' '}
        <a className={styles.retry} href="#connect">
          자료 연결 확인
        </a>
      </p>
    )
  const { twin, baseline } = state.data
  const isCurrent = month?.month === twin.baseDate?.slice(0, 7)
  const difference = averageDifference(month?.netCashFlow, d?.monthlyAverageNetCashFlow)
  const calculation = baseline.calculation
  const pending = calculation?.status === 'PENDING' || calculation?.status === 'RUNNING'
  const missing = [
    d?.remainingFixedCost == null ? '남은 고정비' : '',
    d?.taxReserve == null ? '세금 준비금' : '',
    d?.currentCashBalance == null ? '계좌 잔액' : '',
  ].filter(Boolean)
  const scheduled = (twin.scheduledCashflows ?? [])
    .filter(
      (row) =>
        row.expectedAt &&
        new Date(row.expectedAt).toLocaleDateString('sv-SE', { timeZone: 'Asia/Seoul' }) >=
          (twin.baseDate ?? '') &&
        row.reconciliationStatus !== 'MATCHED',
    )
    .sort((a, b) => a.expectedAt!.localeCompare(b.expectedAt!))
  return (
    <>
      <TwinNotice state={state} compact />
      <TwinSection
        title="달마다 오간 돈"
        right={<span className={styles.note}>단위: 만원</span>}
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
              {m.netCashFlow == null
                ? '확인 전'
                : Math.floor(m.netCashFlow / 10000).toLocaleString('ko-KR')}
            </button>
          ))}
        </div>
      </TwinSection>
      {month?.month && <DiagnosticSummary previewCharts={false} month={month.month} compact />}
      <div className={styles.insight}>
        <p className={styles.note}>
          {isCurrent
            ? d?.availableCash != null
              ? '지금 마음 편히 쓸 수 있는 돈'
              : '현재 확인된 통장 잔액'
            : `${monthLabel(month?.month ?? '')}에 실제로 남은 돈`}
        </p>
        <strong style={{ font: '700 44px/1.1 var(--font-num)' }}>
          {money(isCurrent ? (d?.availableCash ?? d?.currentCashBalance) : month?.netCashFlow)}
        </strong>
        <p className={styles.note}>
          {isCurrent
            ? d?.availableCash != null
              ? `통장 잔액에서 남은 고정비 ${money(d?.remainingFixedCost)}와 세금 준비금 ${money(d?.taxReserve)}을 뺀 금액이에요.`
              : `${missing.join('·') || '현금 범위'} 확인 후 쓸 수 있는 돈을 계산해요. 위 금액은 지출 예정액을 빼기 전 잔액이에요.`
            : '선택한 달에 관측된 들어온 돈에서 나간 돈을 뺀 금액이에요.'}
        </p>
      </div>
      <CashRow
        rows={[
          [`${month?.month ?? '선택 월'} 들어온 돈`, month?.cashIn, '계좌 관측'],
          ['나간 돈', month?.cashOut, '계좌 관측'],
          ['남은 돈', month?.netCashFlow, '계좌 관측 순현금흐름'],
          [
            '평균보다',
            difference == null
              ? '비교 기준 확인 필요'
              : `${difference > 0 ? '+' : ''}${money(difference)}`,
            d?.monthlyAverageNetCashFlow != null
              ? `완료된 달에는 평균 ${money(d.monthlyAverageNetCashFlow)}이 남았어요.`
              : '선택한 달과 완료된 달의 현금흐름이 확인되면 비교할 수 있어요.',
          ],
        ]}
      />
      <TwinSection
        title={`${monthLabel(month.month)} 한 달, 돈이 오간 흐름`}
        note="선택한 달의 실제 거래를 날짜별로 모았어요."
      >
        {costs.isError ? (
          <p role="alert" className={styles.note}>
            거래 흐름을 불러오지 못했어요.{' '}
            <button className={styles.retry} onClick={() => void costs.refetch()}>
              다시 불러오기
            </button>
          </p>
        ) : costs.data ? (
          costs.data.transactionCount > 0 ? (
            <ObservedCashChart key={month.month} month={month.month} rows={costs.data.daily} />
          ) : (
            <p className={styles.note}>선택한 달에 관측된 거래가 없어요.</p>
          )
        ) : (
          <p role="status" className={styles.note}>
            선택한 달의 거래 흐름을 불러오고 있어요.
          </p>
        )}
      </TwinSection>
      {isCurrent && (
        <TwinSection
          title="앞으로 30일, 통장에 남는 돈"
          note={
            daily
              ? '같은 동결 입력으로 계산한 일별 예상이에요. 하루 안의 거래 순서나 최저 잔액을 보장하지 않아요.'
              : pending
                ? '확인한 조건으로 예상 잔액을 계산하고 있어요.'
                : '운영비와 입금 조건을 확인하면 30일 흐름을 볼 수 있어요.'
          }
        >
          {daily ? (
            <DailyForecast baseline={state.data!.baseline} />
          ) : (
            <div className={styles.flowPreparation}>
              <strong>
                {pending
                  ? '예상 잔액 계산 중'
                  : calculation?.status === 'FAILED'
                    ? '계산을 다시 확인해 주세요'
                    : '예상에 필요한 조건을 확인해 주세요'}
              </strong>
              <p className={styles.note}>
                {pending
                  ? '계산이 끝나면 이 자리에 그래프가 표시돼요.'
                  : '저장된 조건을 불러와 빠진 항목만 확인할 수 있어요.'}
              </p>
              {pending ? (
                <button className={styles.retry} onClick={state.refresh}>
                  계산 상태 확인
                </button>
              ) : calculation?.status === 'FAILED' && calculation.retryable ? (
                <button
                  className={styles.button}
                  disabled={state.retrying}
                  onClick={() => void state.retryCalculation()}
                >
                  계산 다시 시도
                </button>
              ) : (
                <button className={styles.button} onClick={() => setEditing(true)}>
                  예상 준비하기
                </button>
              )}
              {state.retryError && <p role="alert">{state.retryError}</p>}
            </div>
          )}
        </TwinSection>
      )}
      {isCurrent && (
        <div className={styles.columns}>
          <TwinSection
            title="앞으로 나갈 돈"
            right={<TwinMoreLink onClick={onPlanned}>＋ 예정 추가</TwinMoreLink>}
          >
            <ScheduledList direction="OUT" rows={scheduled} />
          </TwinSection>
          <TwinSection title="앞으로 들어올 돈">
            <ScheduledList direction="IN" rows={scheduled} />
          </TwinSection>
        </div>
      )}
      <TwinSection
        title={isCurrent ? '무엇에 쓰나요' : `${monthLabel(month?.month ?? '')}에 무엇에 썼나요`}
        note="선택한 달에 관측된 지출을 분류별로 모았어요."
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
        {costs.isError ? (
          <p role="alert" className={styles.note}>
            지출 구성을 불러오지 못했어요.{' '}
            <button className={styles.retry} onClick={() => void costs.refetch()}>
              다시 불러오기
            </button>
          </p>
        ) : costs.data ? (
          <DiagnosticCostChart
            label={`${month?.month} 관측 지출 구성`}
            emptyLabel="선택한 달에 관측된 지출이 없어요."
            diagnostic={{
              monthlyAverageCashOut: costs.data.total,
              monthlyAverageCashOutByCategory: costs.data.rows,
            }}
          />
        ) : (
          <p role="status" className={styles.note}>
            선택한 달의 지출을 모으고 있어요.
          </p>
        )}
      </TwinSection>
      {editing && state.scope && (
        <TwinAssumptionsDialog
          key={`${state.scope.storeId}:${twin.twinVersion}`}
          scope={state.scope}
          twin={twin}
          baseline={baseline}
          onClose={() => setEditing(false)}
          onSaved={(version) => {
            setEditing(false)
            state.selectVersion(version)
          }}
        />
      )}
    </>
  )
}

function ScheduledList({
  direction,
  rows,
}: {
  direction: string
  rows: NonNullable<import('./model').Twin['scheduledCashflows']>
}) {
  const matches = rows.filter((row) => row.direction === direction)
  if (!matches.length)
    return (
      <p className={styles.note}>
        현재 등록된 {direction === 'OUT' ? '지급' : '입금'} 예정이 없어요.
      </p>
    )
  return (
    <ul className={styles.scheduleList}>
      {matches.map((row, index) => (
        <li key={row.scheduledCashflowId ?? index}>
          <span>
            {new Date(row.expectedAt!).toLocaleDateString('ko-KR', {
              timeZone: 'Asia/Seoul',
              month: 'numeric',
              day: 'numeric',
            })}{' '}
            · {categoryLabels[row.category as TransactionCategory] ?? '기타'}
            <small>
              {row.reconciliationStatus === 'UNMATCHED'
                ? '등록된 예정 금액'
                : '등록된 예정 금액 · 정산 확인 필요'}
            </small>
          </span>
          <strong>{money(row.amount)}</strong>
        </li>
      ))}
    </ul>
  )
}
