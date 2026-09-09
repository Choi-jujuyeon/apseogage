import { useState } from 'react'
import { formatWon, formatWonDelta } from '@/shared/lib/money'
import { formatManWon } from '../dashboard/format'
import { monthAt, monthLabel } from '../dashboard/model'
import { PrototypeComparisonTable } from './PrototypeComparisonTable'
import { ComparisonChart } from './ComparisonChart'
import { ReportIntro, CashScenes, ReportCauses, ReportActions } from './ReportSections'
import { comparisonMonths } from './model'
import type { ComparisonSnapshot } from './model'

const range = (base: string) => `${base.replace('-', '.')}–${monthAt(base, 11).replace('-', '.')}`
const moneyClass = (amount: number) =>
  amount < 0 ? 'df-negative' : amount > 0 ? 'df-positive' : ''

export function ComparisonContent({
  data,
  embedded = false,
  pendingAnalysis = false,
  onEdit,
  hideTopEdit,
}: {
  data: ComparisonSnapshot
  embedded?: boolean
  pendingAnalysis?: boolean
  onEdit?: () => void
  hideTopEdit?: boolean
}) {
  const months = comparisonMonths(data)
  const [selectedMonth, setSelectedMonth] = useState(data.plan.summary.minimumBalanceAt.slice(0, 7))
  const [showBaseline, setShowBaseline] = useState(false)
  const [showTable, setShowTable] = useState(false)
  const selected = months.find((m) => m.month === selectedMonth) ?? months[0]!
  const summary = data.plan.summary
  const cardsInMonth = (month: string) =>
    data.report
      ? data.report.schedule
          .filter((item) => item.month === month)
          .map((item) => item.label)
          .join(' · ') || '이 달에는 실행하는 카드가 없어요.'
      : '일정 정보가 아직 제공되지 않았어요.'
  return (
    <div className="rc-content">
      {!embedded && (
        <ol className="rc-steps" aria-label="시뮬레이션 단계">
          {['카드 고르기', '기간 정하기', '유형 정하기', '카드 배치하기', '결과 확인'].map(
            (label, i) => (
              <li key={label} aria-current={i === 4 ? 'step' : undefined}>
                <span aria-hidden="true">{i < 4 ? '✓' : '5'}</span>
                {label}
              </li>
            ),
          )}
        </ol>
      )}
      <ReportIntro data={data} onEdit={onEdit} hideTopEdit={hideTopEdit} />
      <CashScenes data={data} />
      <section className="rc-comparison" aria-labelledby="comparison-heading">
        <div className="rc-chapter">
          <span className="rc-chapter-number">02</span>
          <div>
            <h2 id="comparison-heading">작년과 겹쳐 보기</h2>
            <p>같은 월 위치에서 비교해요. 붉은 선은 이번 계획의 예상 순현금흐름이에요.</p>
          </div>
          <button
            className="rc-outline"
            type="button"
            aria-expanded={showTable}
            aria-controls="comparison-table"
            onClick={() => setShowTable((v) => !v)}
          >
            {showTable ? '표 접기' : '달마다 숫자로 보기'}
          </button>
        </div>
        <div className="rc-toolbar">
          <div className="rc-legends">
            <span className="rc-legend">
              <i className="rc-line-plan" />
              <span>
                <b>현재 계획</b>
                <small>{range(data.plan.basis.baseMonth)} · 예측</small>
              </span>
            </span>
            <span className="rc-legend">
              <i className="rc-line-actual" />
              <span>
                <b>작년 같은 달</b>
                <small>{range(monthAt(data.plan.basis.baseMonth, -12))} · 실제 기록</small>
              </span>
            </span>
            {showBaseline && (
              <span className="rc-legend">
                <i className="rc-line-baseline" />
                <span>
                  <b>기본 예상</b>
                  <small>아무 계획도 적용하지 않은 예상</small>
                </span>
              </span>
            )}
          </div>
          <label className="rc-check">
            <input
              type="checkbox"
              checked={showBaseline}
              onChange={(e) => setShowBaseline(e.target.checked)}
            />
            기본 예상도 보기
          </label>
          <span className="rc-unit">단위: 만원</span>
        </div>
        <ComparisonChart
          months={months}
          selectedMonth={selected.month}
          onSelect={setSelectedMonth}
          showBaseline={showBaseline}
        />
        <section className="rc-month-detail" aria-label="선택 월 비교" aria-live="polite">
          <div className="rc-selected-heading">
            <h3>{monthLabel(selected.month)}</h3>
            <span>{cardsInMonth(selected.month)}</span>
          </div>
          <dl className="rc-month-totals">
            <div>
              <dt>작년 같은 달 · 실제</dt>
              <dd>{selected.actual === null ? '자료 없음' : formatWon(selected.actual)}</dd>
              <small>{monthLabel(selected.actualMonth)}</small>
            </div>
            <div>
              <dt>현재 계획 · 예측</dt>
              <dd className="rc-plan-money">{formatWon(selected.plan.netCashFlow)}</dd>
              <small>{monthLabel(selected.month)}</small>
            </div>
            <div>
              <dt>기본 예상 · 예측</dt>
              <dd>{formatWon(selected.baseline.netCashFlow)}</dd>
              <small>계획을 적용하지 않은 경우</small>
            </div>
            <div>
              <dt>계획으로 달라지는 돈</dt>
              <dd className={moneyClass(selected.delta)}>{formatWonDelta(selected.delta)}</dd>
              <small>현재 계획 − 기본 예상</small>
            </div>
          </dl>
          <dl className="rc-flow-detail">
            <div>
              <dt>현재 계획 유입</dt>
              <dd>{formatWon(selected.plan.inflow)}</dd>
            </div>
            <div>
              <dt>현재 계획 유출</dt>
              <dd>{formatWon(selected.plan.outflow)}</dd>
            </div>
            <div>
              <dt>월말 잔액 · 별도 지표</dt>
              <dd>{formatWon(selected.plan.endingBalance)}</dd>
            </div>
          </dl>
        </section>
        {showTable && (
          <PrototypeComparisonTable
            data={data}
            selectedMonthIndex={months.indexOf(selected)}
            onSelectMonth={(index) => setSelectedMonth(months[index]!.month)}
          />
        )}
      </section>
      <ReportCauses data={data} pendingAnalysis={pendingAnalysis} />
      <ReportActions data={data} onEdit={onEdit} pendingAnalysis={pendingAnalysis} />
      <details className="rc-basis">
        <summary>위험 지표와 데이터 기준</summary>
        <section aria-label="위험 지표" className="rc-risk-grid">
          <div>
            <span>1년 순현금흐름</span>
            <strong>{formatManWon(summary.annualNetCashFlow)}</strong>
            <small>월평균 {formatWon(summary.averageMonthlyNetCashFlow)}</small>
          </div>
          <div>
            <span>기본 예상 대비 · 1년</span>
            <strong>{formatWonDelta(data.annualNetCashFlowDelta)}</strong>
            <small>같은 기준의 계획 − 기본 예상</small>
          </div>
          <div>
            <span>예상 최저 잔액</span>
            <strong>{formatWon(summary.minimumBalance)}</strong>
            <small>
              {summary.minimumBalanceAt} ·{' '}
              {summary.riskResolution === 'DAILY' ? '일별 계산' : '월말 계산'}
            </small>
          </div>
          <div>
            <span>순현금흐름이 음수인 달</span>
            <strong>{summary.negativeMonthCount}개월</strong>
            <small>유출이 유입보다 많은 달</small>
          </div>
          <div>
            <span>최초 자금 부족 · Cash Gap</span>
            <strong>{summary.firstCashGapAt ?? '계산 범위에서 없음'}</strong>
            <small>예상 잔액이 0원 미만</small>
          </div>
          <div>
            <span>월말 보유 목표 미달</span>
            <strong>{summary.reserveBreachMonthCount}개월</strong>
            <small>자금 부족과 별도 판단</small>
          </div>
        </section>
        {summary.riskResolution === 'MONTHLY' && (
          <p>월말 자료 기준이므로 월중 자금 부족 여부는 별도 확인이 필요합니다.</p>
        )}
        <ul>
          {data.limitations.map((note) => (
            <li key={note}>{note}</li>
          ))}
        </ul>
        <p>
          계산 기준 {data.asOf} · 기준월 {data.plan.basis.baseMonth}
        </p>
        <p className="rc-version">
          결과 {data.plan.id} · Scenario {data.scenarioVersion} · Twin {data.plan.basis.twinVersion}{' '}
          · Engine {data.plan.basis.engineVersion}
        </p>
        <p className="rc-version">
          비교 기본 예상 {data.baseline.id} · 두 결과는 같은 기간·Twin·Engine 기준입니다.
        </p>
      </details>
    </div>
  )
}
