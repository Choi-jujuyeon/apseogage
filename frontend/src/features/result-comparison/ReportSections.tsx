import { Fragment } from 'react'
import type { ReactNode } from 'react'
import { formatManWon } from '../dashboard/format'
import { formatWonDelta } from '@/shared/lib/money'
import type { ComparisonSnapshot } from './model'

// Structure and measurements ported from final prototype's SimReport, not ResultScreen.
export function Chapter({
  number,
  title,
  note,
  right,
}: {
  number: string
  title: string
  note?: string
  right?: ReactNode
}) {
  return (
    <div className="rc-chapter">
      <span className="rc-chapter-number">{number}</span>
      <div>
        <h2>{title}</h2>
        {note && <p>{note}</p>}
      </div>
      {right}
    </div>
  )
}

const pending = '배치 편집·최종 저장은 아직 연결 전이에요.'
export function EditButton({ onEdit }: { onEdit?: () => void }) {
  return (
    <button
      type="button"
      className="rc-action"
      disabled={!onEdit}
      onClick={onEdit}
      title={onEdit ? undefined : pending}
      aria-describedby={onEdit ? undefined : 'report-action-note'}
    >
      ‹ &nbsp; 배치 다시 하기
    </button>
  )
}

export function ReportIntro({
  data,
  onEdit,
  hideTopEdit,
}: {
  data: ComparisonSnapshot
  onEdit?: () => void
  hideTopEdit?: boolean
}) {
  const r = data.report
  return (
    <header className="rc-intro">
      <div className="rc-verdict-row">
        <span className={`rc-verdict rc-tone-${r?.verdict.tone ?? 'neutral'}`}>
          {r?.verdict.label ?? '판정 정보 없음'}
        </span>
        <span className="rc-context">
          {r ? `${r.policyLabel} · 카드 ${r.cardCount}장 · ` : ''}앞으로 12개월 ·{' '}
          <span>{data.plan.label}</span>
        </span>
        {data.isSample && <span className="rc-sample">샘플 데이터</span>}
        {!hideTopEdit && <EditButton onEdit={onEdit} />}
      </div>
      <h1>{r?.verdict.headline ?? '판정 정보 미제공'}</h1>
      <p>
        {r?.verdict.description ?? '판정·원인 데이터가 제공되면 같은 위치에서 확인할 수 있어요.'}
      </p>
      {data.isSample && (
        <p className="rc-sample-note">
          화면 확인용 샘플이며, 방금 편집한 배치의 계산 결과가 아닙니다.
        </p>
      )}
    </header>
  )
}

export function CashScenes({ data }: { data: ComparisonSnapshot }) {
  const r = data.report,
    s = data.plan.summary
  const scenes = [
    {
      label: '관측 잔액 · 실제 기록',
      value: r ? formatManWon(r.currentBalance) : '자료 없음',
      note: r?.currentBalanceObservedAt
        ? `관측 시각 ${r.currentBalanceObservedAt}`
        : '관측 시각 미제공 · 현재 잔액과 다를 수 있어요',
      tone: '',
    },
    {
      label: `${s.minimumBalanceAt} · 최저 잔액 · 예측`,
      value: formatManWon(s.minimumBalance),
      note:
        s.riskResolution === 'DAILY'
          ? '일별 계산에서 가장 적게 남는 날'
          : '월말 계산 기준 · 월중 위험 별도 확인',
      tone: 'rc-cash-low',
    },
    {
      label: '1년 뒤 잔액 · 예측',
      value: formatManWon(data.plan.monthly[11]!.endingBalance),
      note: `카드를 안 할 때 ${formatManWon(data.baseline.monthly[11]!.endingBalance)}`,
      tone: '',
    },
  ]
  return (
    <section className="rc-section">
      <Chapter
        number="01"
        title="시뮬레이션 예측 · 통장은 이렇게 흘러갈 것 같아요"
        note="확정된 미래가 아니라, 고른 카드를 그대로 실행했을 때의 예측값이에요. 실제와 다를 수 있어요."
        right={<span className="rc-prediction-tag">예측값</span>}
      />
      <div className="rc-scenes-grid">
        <section aria-label="잔액 세 장면" className="rc-cash-scenes">
          {scenes.map((scene, i) => (
            <Fragment key={scene.label}>
              {i > 0 && (
                <span className="rc-cash-arrow" aria-hidden="true">
                  →
                </span>
              )}
              <div className={`rc-cash-card ${scene.tone}`}>
                <span>{scene.label}</span>
                <strong>{scene.value}</strong>
                <p>{scene.note}</p>
              </div>
            </Fragment>
          ))}
        </section>
        <section aria-label="운영 유형 적합도" className="rc-fit">
          <div className="rc-fit-title">
            <h3>{r?.policyLabel ?? '운영 유형'}에 맞았나요</h3>
            {!!r?.goalChecks.length && (
              <span className={r.goalChecks.every((c) => c.passed) ? 'df-positive' : 'df-negative'}>
                {r.goalChecks.filter((c) => c.passed).length}/{r.goalChecks.length}
              </span>
            )}
          </div>
          {r?.goalChecks.length ? (
            r.goalChecks.map((c) => (
              <div key={c.label} className="rc-fit-check">
                <span
                  className={c.passed ? 'is-passed' : ''}
                  aria-label={c.passed ? '충족' : '미달'}
                >
                  {c.passed ? '✓' : '·'}
                </span>
                <p>
                  {c.passed ? '충족' : '미충족'} · {c.label}
                </p>
              </div>
            ))
          ) : (
            <p>적합도 평가 미제공 · 운영 유형 평가를 아직 받지 못했어요.</p>
          )}
        </section>
      </div>
      {s.riskResolution === 'MONTHLY' && (
        <p className="rc-pending">월말 자료 기준이므로 월중 자금 부족을 배제할 수 없어요.</p>
      )}
    </section>
  )
}

export function ReportCauses({
  data,
  pendingAnalysis = false,
}: {
  data: ComparisonSnapshot
  pendingAnalysis?: boolean
}) {
  const r = data.report,
    items = r?.contributions
  // Relative bar widths are drawing geometry, not contribution calculation.
  const scale = Math.max(1, ...(items ?? []).map((c) => Math.abs(c.amount)))
  return (
    <section className="rc-section">
      <Chapter number="03" title="왜 이렇게 됐고, 어떻게 개선하면 좋을까?" />
      <div className="rc-causes-grid">
        <section className="rc-cause-panel" aria-label="위험 원인">
          <span className="rc-eyebrow">
            가장 적게 남는 시점 · {data.plan.summary.minimumBalanceAt}
          </span>
          <h3>
            {pendingAnalysis
              ? '원인 분석 연동 전'
              : (r?.cause.title ?? '원인 분석을 아직 받지 못했어요.')}
          </h3>
          <p>
            {(pendingAnalysis ? undefined : r?.cause.description) ??
              '금액만으로 원인을 추측하지 않고, 계산 결과의 근거를 기다려요.'}
          </p>
          <dl>
            {!pendingAnalysis &&
              r?.cause.rows.map((row) => (
                <div key={row.label}>
                  <dt>{row.label}</dt>
                  <dd className={row.amount < 0 ? 'df-negative' : ''}>
                    {formatManWon(row.amount)}
                  </dd>
                </div>
              ))}
          </dl>
        </section>
        <section className="rc-improvement-panel" aria-label="개선 방법">
          <span className="rc-eyebrow">개선 방법</span>
          <h3>이렇게 바꿔보면</h3>
          <p>실행 월이나 조건을 바꿔 다시 계산한 결과를 이곳에서 비교해요.</p>
          <p className="rc-pending">
            Engine 개선안 연동 전이에요. 검증된 후보가 없으므로 더 안전한 배치를 단정하지 않아요.
          </p>
          <button
            className="rc-action"
            type="button"
            disabled
            title="Engine 후보 결과·배치 적용 연동 전"
          >
            개선안 확인하기 ›
          </button>
        </section>
      </div>
      <section className="rc-contributions" aria-label="카드별 영향">
        <div className="rc-contribution-heading">
          <div>
            <h3>어느 카드 때문에 이렇게 됐나</h3>
            <p>
              왼쪽은 현금이 줄어든 영향, 오른쪽은 늘어난 영향이에요. 직접 비용과 연동 비용까지
              반영한 결과예요.
            </p>
          </div>
          <div>
            <span>1년 동안 쌓인 영향</span>
            <strong
              className={
                r?.contributionTotal == null || r.contributionTotal === 0
                  ? ''
                  : r.contributionTotal < 0
                    ? 'df-negative'
                    : 'df-positive'
              }
            >
              {r?.contributionTotal != null
                ? formatManWon(r.contributionTotal, true)
                : '합계 미제공'}
            </strong>
          </div>
        </div>
        {items?.length ? (
          items.map((c) => (
            <div className="rc-contribution-row" key={c.name}>
              <span className="rc-contribution-icon" aria-hidden="true">
                ↗
              </span>
              <b>{c.name}</b>
              <div className="rc-diverging" aria-hidden="true">
                <span>
                  {c.amount < 0 && (
                    <i style={{ width: `${(Math.abs(c.amount) / scale) * 100}%` }} />
                  )}
                </span>
                <span>
                  {c.amount > 0 && <i style={{ width: `${(c.amount / scale) * 100}%` }} />}
                </span>
              </div>
              <strong
                className={c.amount === 0 ? '' : c.amount < 0 ? 'df-negative' : 'df-positive'}
                title={formatWonDelta(c.amount)}
              >
                {formatManWon(c.amount, true)}
              </strong>
              <small>{c.note}</small>
            </div>
          ))
        ) : (
          <p className="rc-pending">
            {items
              ? '이 결과에는 카드별 영향 항목이 없어요.'
              : '기여도 미제공 · 카드별 기여도는 아직 제공되지 않았어요.'}
          </p>
        )}
      </section>
    </section>
  )
}

export function ReportActions({
  data,
  onEdit,
  pendingAnalysis = false,
}: {
  data: ComparisonSnapshot
  onEdit?: () => void
  pendingAnalysis?: boolean
}) {
  return (
    <footer className="rc-report-footer">
      <div>
        <h3>계산에 쓴 값</h3>
        <p>
          기준월 {data.plan.basis.baseMonth} · {data.report?.cardCount ?? '확인 중'}장의 카드 ·{' '}
          {data.report?.policyLabel ?? '운영 유형 확인 중'} · 같은 Twin·Engine 기준의 결과예요.
        </p>
        <p id="report-action-note">
          저장은 FE-015 연동 전이에요.{' '}
          {data.isSample && '현재 화면은 샘플 결과이며 실제 저장되지 않아요.'}
        </p>
        {pendingAnalysis && <p>상세 출처·계산 근거 연결은 별도 작업으로 진행해요.</p>}
      </div>
      <div className="rc-footer-actions">
        <EditButton onEdit={onEdit} />
        <button
          className="rc-action rc-primary"
          type="button"
          disabled
          aria-describedby="report-action-note"
        >
          이 계획을 목표로 저장 &nbsp; ›
        </button>
      </div>
    </footer>
  )
}
