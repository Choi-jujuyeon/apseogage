import type { ReactNode } from 'react'
import { money } from './model'
import { useTwin } from './useTwin'
import styles from './twin.module.css'

export function TwinNotice({ state }: { state: ReturnType<typeof useTwin> }) {
  if (state.error)
    return (
      <div role="alert" className={styles.note}>
        분석 자료를 불러오지 못했어요. 로그인과 가게 선택을 확인해 주세요.{' '}
        <button className={styles.retry} onClick={state.refresh}>
          다시 불러오기
        </button>
      </div>
    )
  if (state.loading)
    return (
      <p role="status" className={styles.note}>
        분석 자료를 확인하고 있어요.
      </p>
    )
  if (!state.scope) return <p className={styles.note}>로그인하고 분석할 가게를 선택해 주세요.</p>
  return null
}
export function TwinSection({
  title,
  note,
  children,
  right,
}: {
  title: string
  note?: string
  children: ReactNode
  right?: ReactNode
}) {
  return (
    <section className={styles.section}>
      <div style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
        <div style={{ flex: 1 }}>
          <h2 className={styles.title}>{title}</h2>
          {note && <p className={styles.note}>{note}</p>}
        </div>
        {right}
      </div>
      {children}
    </section>
  )
}
export function TwinMoreLink({ children, onClick }: { children: ReactNode; onClick?: () => void }) {
  return (
    <button className={styles.moreLink} onClick={onClick} disabled={!onClick}>
      {children}
      <span aria-hidden="true">›</span>
    </button>
  )
}
export function SimulationButton({
  ready,
  onClick,
  label = '시뮬레이션 돌려보기',
}: {
  ready: boolean
  onClick?: () => void
  label?: string
}) {
  return (
    <button
      className={styles.button}
      disabled={!ready || !onClick}
      onClick={onClick}
      title={!ready ? '비용·정산·지급 일정과 현금 예상 자료가 더 필요해요.' : undefined}
    >
      {label}
    </button>
  )
}
export function RevenueForecast({ state }: { state: ReturnType<typeof useTwin> }) {
  return (
    <details className={styles.section}>
      <summary>12개월 예상 매출과 자료 범위</summary>
      <p className={styles.note}>
        매출 전망은 실제 입금이나 순현금흐름이 아니에요. 비용·정산·지급 일정이 부족해 현금 예상과
        위험 판단은 아직 제공되지 않아요.
      </p>
      {state.data ? (
        <div className={styles.scroll}>
          <table className={styles.table}>
            <thead>
              <tr>
                <th>예상 월</th>
                <th>예상 매출</th>
                <th>예상 비용</th>
                <th>예상 순현금흐름</th>
              </tr>
            </thead>
            <tbody>
              {state.data.baseline.monthly!.map((row) => (
                <tr key={row.month}>
                  <td>{row.month}</td>
                  <td>{money(row.revenue)}</td>
                  <td>{money(row.cost)}</td>
                  <td>{money(row.netCashFlow)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : (
        <p className={styles.note}>자료 부족</p>
      )}
    </details>
  )
}
export function TwinReport({
  onReview,
  onSimulate,
  onDash,
}: {
  onReview?: () => void
  onSimulate?: () => void
  onDash?: () => void
}) {
  const state = useTwin()
  const d = state.data?.twin.diagnostic
  return (
    <div className={styles.report}>
      <header className={styles.section}>
        <h1 className={styles.heading}>가게 분석 결과</h1>
        <p className={styles.note}>
          저장된 계좌 관측 자료의 요약이에요. 전체 가게 거래가 모두 포함되었다는 뜻은 아니에요.
        </p>
        <TwinNotice state={state} />
      </header>
      <div className={styles.averages}>
        {[
          ['월평균 들어오는 돈', d?.monthlyAverageCashIn, 'var(--money-in)'],
          ['월평균 나가는 돈', d?.monthlyAverageCashOut, 'var(--money-out)'],
          ['월평균 남는 돈', null, 'var(--text-title)'],
        ].map(([label, value, color]) => (
          <div key={String(label)} className={styles.metric}>
            <span className={styles.note}>{label}</span>
            <strong style={{ color: String(color) }}>
              {money(value as number | null | undefined)}
            </strong>
          </div>
        ))}
      </div>
      <div className={styles.columns}>
        <TwinSection
          title="돈은 어디에 쓰이나요"
          note="비용 분류별 집계 자료가 아직 제공되지 않았어요."
        >
          <div className={styles.emptyChart}>
            <strong>자료 부족</strong>
            <p className={styles.note}>지출 비중과 가장 큰 지출을 확인할 수 없어요.</p>
          </div>
        </TwinSection>
        <div className={styles.section} style={{ gap: 18 }}>
          <div>
            {[
              ['가장 큰 지출', '자료 부족', '비용 분류별 집계 미제공'],
              [
                '반복으로 잡힌 항목',
                d?.recurringPatternCount == null ? '자료 부족' : `${d.recurringPatternCount}개`,
                '저장된 반복 흐름 기준',
              ],
              [
                '분석 기간',
                d?.analysisStart && d.analysisEnd
                  ? `${d.analysisStart.slice(0, 10)} ~ ${d.analysisEnd.slice(0, 10)}`
                  : '자료 부족',
                d?.transactionCount == null
                  ? '분석 기간 확인 전'
                  : `분석 기간 전체 ${d.transactionCount.toLocaleString()}건 · 월평균 계산 가능 ${d.eligibleMonthCount ?? '—'}개월`,
              ],
            ].map(([label, value, note]) => (
              <div key={label} className={styles.row}>
                <div>
                  {label}
                  <p className={styles.note}>{note}</p>
                </div>
                <span>{value}</span>
              </div>
            ))}
          </div>
          <div className={styles.review}>
            <strong>
              확인할 거래 {d?.unclassifiedCount == null ? '확인 전' : `${d.unclassifiedCount}건`}
            </strong>
            <p className={styles.note}>
              분류와 반복 후보를 확인해 주세요. 확인해도 현금 예상 준비가 완료되는 것은 아니에요.
            </p>
            <button className={styles.button} onClick={onReview} disabled={!onReview}>
              거래 확인하러 가기
            </button>
          </div>
        </div>
      </div>
      <RevenueForecast state={state} />
      <div className={styles.section}>
        <p className={styles.note}>
          자료 부족 · 비용·정산·지급 일정과 현금 예상이 준비되면 새 시뮬레이션을 시작할 수 있어요.
        </p>
        <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap' }}>
          {onDash && (
            <button className={styles.button} onClick={onDash}>
              내 가게 진단 보기
            </button>
          )}
          <SimulationButton ready={state.simulationReady} onClick={onSimulate} />
        </div>
      </div>
    </div>
  )
}
