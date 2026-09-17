import { Fragment, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { formatWon } from '@/shared/lib/money'
import { monthAt } from '@/features/dashboard/model'
import type { ReadScope } from '@/features/diagnostic-summary/api'
import { Chapter, EditButton } from './ReportSections'
import { ComparisonChart } from './ComparisonChart'
import { loadSimulationDaily, type SimulationReport } from './result-api'

export function ResultFinancialSections({
  report,
  reason,
  retry,
  fetching,
  scope,
  scopeKey,
}: {
  report?: SimulationReport
  reason: string | null
  retry?: () => void
  fetching: boolean
  scope: ReadScope | null
  scopeKey: readonly unknown[]
}) {
  const [selectedMonth, setSelectedMonth] = useState('')
  const [showBaseline, setShowBaseline] = useState(false)
  const chosen =
    report?.scenarioMonthly.find((m) => m.month === selectedMonth) ?? report?.scenarioMonthly[0]
  const baseline = report?.baselineMonthly.find((m) => m.month === chosen?.month)
  const goalLabels = {
    MET: '목표를 충족했어요.',
    TARGET_SHORTFALL: '월말 보유 목표에 미달하는 달이 있어요.',
    INFEASIBLE: '현금 부족 또는 실행 제약을 확인해 주세요.',
    NOT_EVALUABLE: '평가에 필요한 자료가 부족해요.',
  }
  const values = [null, report?.dailyRisk.minimumBalance, report?.summary.endingBalance]
  const notes = [
    '마지막 확인 잔액은 제공되지 않았어요.',
    report
      ? `${report.dailyRisk.minimumBalanceAt} · 30일 일별 최저 잔액`
      : '일별 잔액 자료를 확인할 수 없어요.',
    report
      ? `${report.scenarioMonthly.at(-1)!.month} · 월말 잔액`
      : '월별 잔액 자료를 확인할 수 없어요.',
  ]
  return (
    <>
      <header className="rc-intro">
        <div className="rc-verdict-row">
          <span
            className={`rc-verdict rc-tone-${!report ? 'neutral' : report.verdict.level === 'SAFE' ? 'positive' : report.verdict.level === 'CRITICAL' ? 'negative' : 'warning'}`}
          >
            {!report
              ? '판정 확인 불가'
              : { SAFE: '안전 범위', WARNING: '주의', CRITICAL: '현금 부족' }[report.verdict.level]}
          </span>
          <span className="rc-context">시뮬레이션 결과</span>
          <EditButton />
        </div>
        <h1>{report?.verdict.reason ?? '계산 결과를 확인해요'}</h1>
        <p className="rc-pending">
          {report
            ? `기준월 ${report.basis.baseMonth} · ${report.resultKind === 'REEVALUATED' ? '재평가 결과' : '최종 결과'}`
            : '저장된 계산 결과를 확인하고 있어요.'}
        </p>
        {reason && (
          <div role={retry ? 'alert' : 'status'} className="rc-analysis-refresh">
            <p>{reason}</p>
            {retry && (
              <button className="rc-action" disabled={fetching} onClick={retry}>
                계산 결과 다시 불러오기
              </button>
            )}
          </div>
        )}
      </header>
      <section className="rc-section" aria-label="잔액과 운영 유형">
        <Chapter number="01" title="시뮬레이션 예측 · 통장은 이렇게 흘러갈 것 같아요" />
        <div className="rc-scenes-grid">
          <section className="rc-cash-scenes" aria-label="잔액 세 장면">
            {['마지막으로 확인한 통장 잔액', '가장 빠듯할 때 남을 돈', '1년 뒤 통장에 남을 돈'].map(
              (label, i) => (
                <Fragment key={label}>
                  {i > 0 && (
                    <span className="rc-cash-arrow" aria-hidden="true">
                      →
                    </span>
                  )}
                  <div className="rc-cash-card">
                    <span>{label}</span>
                    <strong>{values[i] == null ? '자료 없음' : formatWon(values[i]!)}</strong>
                    <p>{notes[i]}</p>
                  </div>
                </Fragment>
              ),
            )}
          </section>
          <section className="rc-fit" aria-label="운영 유형 적합도">
            <h3>운영 유형에 맞았나요</h3>
            <p>
              {report?.operatingPolicy
                ? report.operatingPolicy.profileType === 'KEEP_RESERVE'
                  ? '지키기형'
                  : '최고 매출형'
                : '선택한 운영 유형이 제공되지 않았어요.'}
            </p>
            <p>
              {report?.goalEvaluation
                ? goalLabels[report.goalEvaluation.status]
                : '유형 목표 평가가 제공되지 않았어요.'}
            </p>
            {report?.goalEvaluation && report.goalEvaluation.status !== 'NOT_EVALUABLE' && (
              <p>목표 미달 {report.goalEvaluation.shortfallMonthCount}개월</p>
            )}
          </section>
        </div>
        {report && (
          <details className="rc-evidence">
            <summary>월말 위험과 계산 기준 확인</summary>
            <p>
              최저 월말 잔액 {formatWon(report.monthlyRisk.minimumMonthEndBalance)} ·{' '}
              {report.monthlyRisk.minimumMonthEndBalanceMonth}
            </p>
            <p>
              월말 현금 부족 {report.monthlyRisk.firstCashGapMonth ?? '없음'} · 최소 유지 잔액 미달{' '}
              {report.monthlyRisk.reserveBreachMonthCount}개월
            </p>
            <p>
              일별 평가 {report.dailyRisk.riskBasis.from} ~ {report.dailyRisk.riskBasis.to} · 월별
              평가는 월중 위험을 판정하지 않아요.
            </p>
            {[
              ...report.dailyRisk.riskBasis.limitations,
              ...report.monthlyRisk.riskBasis.limitations,
            ].map((v, i) => (
              <p key={i}>{v}</p>
            ))}
          </details>
        )}
        {report && scope && (
          <ResultDaily
            key={report.resultId + JSON.stringify(scopeKey)}
            report={report}
            scope={scope}
            scopeKey={scopeKey}
          />
        )}
      </section>
      <section className="rc-comparison" aria-label="월별 비교">
        <Chapter number="02" title="작년과 겹쳐 보기" />
        {report && report.baselineMonthly.length === 12 && (
          <label className="rc-baseline-toggle">
            <input
              type="checkbox"
              checked={showBaseline}
              onChange={(e) => setShowBaseline(e.target.checked)}
            />{' '}
            기본 예상도 보기
          </label>
        )}
        {report && report.baselineMonthly.length === 12 ? (
          <ComparisonChart
            selectedMonth={chosen!.month}
            onSelect={setSelectedMonth}
            showBaseline={showBaseline}
            months={report.scenarioMonthly.map((m, i) => ({
              month: m.month,
              actual:
                report.historicalActualMonthly.find((a) => a.month === monthAt(m.month, -12))
                  ?.netCashFlow ?? null,
              plan: { ...m, inflow: m.cashIn, outflow: m.cashOut },
              baseline: {
                ...report.baselineMonthly[i]!,
                inflow: report.baselineMonthly[i]!.cashIn,
                outflow: report.baselineMonthly[i]!.cashOut,
              },
            }))}
          />
        ) : (
          <div
            className="rc-pending"
            style={{
              minHeight: 220,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            월별 비교 자료가 아직 제공되지 않았어요.
          </div>
        )}
        {report && (
          <>
            <p className="rc-pending">
              붉은 선은 계획의 순현금흐름이에요. {showBaseline && '점선은 기본 예상이에요.'}{' '}
              {report.historicalActualMonthly.length === 0
                ? '작년 실제 자료는 아직 제공되지 않았어요.'
                : ''}
            </p>
            <section aria-label="선택 월 비교">
              <h3>{chosen!.month} · 순현금흐름</h3>
              <p>
                계획 {formatWon(chosen!.netCashFlow)} · 기본 예상{' '}
                {baseline ? formatWon(baseline.netCashFlow) : '자료 없음'}
              </p>
              <p>계획 월말 잔액 {formatWon(chosen!.endingBalance)}</p>
              <p>
                {chosen!.revenue != null && chosen!.operatingExpense != null
                  ? `매출 ${formatWon(chosen!.revenue)} · 운영비 ${formatWon(chosen!.operatingExpense)}`
                  : '매출·운영비 손익 자료는 제공되지 않았어요.'}{' '}
                순현금흐름과 손익은 다른 지표예요.
              </p>
            </section>
          </>
        )}
      </section>
    </>
  )
}

function ResultDaily({
  report,
  scope,
  scopeKey,
}: {
  report: SimulationReport
  scope: ReadScope
  scopeKey: readonly unknown[]
}) {
  const [open, setOpen] = useState(false)
  const query = useQuery({
    queryKey: ['simulation-result-daily', ...scopeKey, report.resultId, report.basis],
    queryFn: ({ signal }) => loadSimulationDaily(scope, report.resultId, report.basis, signal),
    enabled: open,
    retry: false,
    refetchOnWindowFocus: false,
  })
  const data = !query.isError ? query.data : undefined
  return (
    <div className="rc-evidence">
      <button className="rc-action" aria-expanded={open} onClick={() => setOpen((v) => !v)}>
        {open ? '일별 흐름 접기' : '30일 일별 흐름 확인'}
      </button>
      {open && (
        <>
          {query.isError ? (
            <p role="alert">
              일별 흐름을 불러오지 못했어요.{' '}
              <button
                className="rc-action"
                onClick={() => void query.refetch()}
                disabled={query.isFetching}
              >
                일별 흐름 다시 불러오기
              </button>
            </p>
          ) : !data ? (
            <p role="status">일별 흐름을 불러오고 있어요.</p>
          ) : data.days.length === 0 ? (
            <p>저장된 일별 흐름이 없어요.</p>
          ) : (
            <div className="rc-chart-scroll">
              <table aria-label="30일 일별 현금흐름">
                <thead>
                  <tr>
                    <th>날짜</th>
                    <th>시작 잔액</th>
                    <th>유입</th>
                    <th>유출</th>
                    <th>종료 잔액</th>
                  </tr>
                </thead>
                <tbody>
                  {data.days.map((d) => (
                    <Fragment key={d.date}>
                      <tr>
                        <th scope="row">{d.date}</th>
                        <td>{formatWon(d.startingBalance)}</td>
                        <td>{formatWon(d.cashIn)}</td>
                        <td>{formatWon(d.cashOut)}</td>
                        <td>{formatWon(d.endingBalance)}</td>
                      </tr>
                      {d.events.length > 0 && (
                        <tr>
                          <td colSpan={5}>
                            <details>
                              <summary>현금흐름 근거 {d.events.length}건</summary>
                              {d.events.map((e) => (
                                <p key={e.eventId}>
                                  {e.label ?? '이벤트 이름 미제공'} ·{' '}
                                  {e.direction === 'IN' ? '유입' : '유출'} {formatWon(e.amount)} ·{' '}
                                  {e.status} · {e.sourceType}
                                </p>
                              ))}
                            </details>
                          </td>
                        </tr>
                      )}
                    </Fragment>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </div>
  )
}

export function ResultSuggestions({ report }: { report?: SimulationReport }) {
  const [index, setIndex] = useState(0)
  const suggestions = report?.improvementSuggestions ?? []
  const suggestion = suggestions[Math.min(index, suggestions.length - 1)]
  return (
    <section className="rc-improvement-panel" aria-label="Engine 개선 방법">
      <span className="rc-eyebrow">계산된 개선 방법</span>
      <h3>이렇게 바꿔보면</h3>
      {suggestion ? (
        <>
          <p>{suggestion.change}</p>
          <p>
            후보 최저 잔액 {formatWon(suggestion.minimumBalance)} · 변화{' '}
            {formatWon(suggestion.minimumBalanceDelta)}
          </p>
          {[...(suggestion.tradeoffs ?? []), ...suggestion.evidence, ...suggestion.limitations].map(
            (v, i) => (
              <p key={i}>{v}</p>
            ),
          )}
          <p>
            {Math.min(index + 1, suggestions.length)} / {suggestions.length}
          </p>
          <button
            className="rc-action"
            onClick={() => setIndex((i) => (i + 1) % suggestions.length)}
            disabled={suggestions.length < 2}
          >
            다음 안 보여주기
          </button>
        </>
      ) : (
        <p>저장된 개선안이 아직 제공되지 않았어요.</p>
      )}
    </section>
  )
}
