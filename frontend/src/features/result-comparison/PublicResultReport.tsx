import { useQuery } from '@tanstack/react-query'
import { Fragment } from 'react'
import { ApiError } from '@/shared/api'
import { formatWon } from '@/shared/lib/money'
import { displayTime } from '@/features/diagnostic-summary/api'
import { useReadScope } from '@/features/diagnostic-summary/scope'
import { isPublicResultId, loadResultExplanation } from './explanation-api'
import { Chapter, EditButton } from './ReportSections'
import styles from './ResultReport.module.css'
import '../dashboard/dashboard.css'
import './comparison.css'
import './analysis.css'

/** Existing report geometry, with missing SIM-02 sections left explicitly unavailable. */
export function PublicResultReport({ resultId }: { resultId: string }) {
  const context = useReadScope()
  const scope = context.scope
  const validId = isPublicResultId(resultId)
  const query = useQuery({
    queryKey: ['result-explanation', ...context.key, resultId],
    queryFn: ({ signal }) => loadResultExplanation(scope!, resultId, signal),
    enabled: !!scope && validId,
    retry: false,
    refetchOnWindowFocus: false,
  })
  // Failed revalidation can mean the result is no longer accessible; hide cached facts too.
  const data = validId && scope && !query.isError ? query.data : undefined
  const verified = data?.explanationStatus === 'VERIFIED' && data.verification.mismatchCount === 0
  const apiError = query.error instanceof ApiError ? query.error : null
  const reason = !validId
    ? '결과 주소를 확인해 주세요.'
    : (context.reason ??
      (query.isError
        ? apiError?.status === 404
          ? '이 가게에서 확인할 수 있는 결과가 없어요.'
          : apiError?.body.code === 'EXPLANATION_NOT_AVAILABLE_FOR_PREVIEW'
            ? '미리보기 결과에는 설명이 제공되지 않아요.'
            : '결과 설명을 불러오지 못했어요.'
        : !data
          ? '결과 설명을 불러오고 있어요.'
          : null))
  const retry =
    context.retryScope ??
    (scope && validId && query.isError
      ? () => {
          void query.refetch()
        }
      : undefined)
  return (
    <div className={`df-app ${styles.root}`}>
      <div className="rc-content">
        <header className="rc-intro">
          <div className="rc-verdict-row">
            <span className="rc-verdict rc-tone-neutral">판정 확인 불가</span>
            <span className="rc-context">시뮬레이션 결과</span>
            <EditButton />
          </div>
          <h1>계산 결과를 확인해요</h1>
          <p className="rc-pending">
            결과 설명을 확인할 수 있어요. 잔액·월별 비교는 아직 제공되지 않아요.
          </p>
        </header>
        <section className="rc-section" aria-label="잔액과 운영 유형">
          <Chapter number="01" title="시뮬레이션 예측 · 통장은 이렇게 흘러갈 것 같아요" />
          <div className="rc-scenes-grid">
            <section className="rc-cash-scenes" aria-label="잔액 세 장면">
              {[
                '마지막으로 확인한 통장 잔액',
                '가장 빠듯할 때 남을 돈',
                '1년 뒤 통장에 남을 돈',
              ].map((label, index) => (
                <Fragment key={label}>
                  {index > 0 && (
                    <span className="rc-cash-arrow" aria-hidden="true">
                      →
                    </span>
                  )}
                  <div className="rc-cash-card">
                    <span>{label}</span>
                    <strong>자료 없음</strong>
                    <p>잔액 자료가 아직 제공되지 않았어요.</p>
                  </div>
                </Fragment>
              ))}
            </section>
            <section className="rc-fit" aria-label="운영 유형 적합도">
              <h3>운영 유형에 맞았나요</h3>
              <p>고른 운영 유형에 맞는지 아직 확인할 수 없어요.</p>
            </section>
          </div>
        </section>
        <section className="rc-comparison" aria-label="월별 비교">
          <Chapter number="02" title="작년과 겹쳐 보기" />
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
        </section>
        <section className="rc-section" aria-label="결과 설명">
          <Chapter number="03" title="왜 이렇게 됐고, 어떻게 개선하면 좋을까?" />
          {reason && (
            <div
              className="rc-analysis-refresh"
              role={query.isError || !validId ? 'alert' : 'status'}
            >
              <p>{reason}</p>
              {retry && (
                <button
                  className="rc-action"
                  type="button"
                  onClick={retry}
                  disabled={query.isFetching}
                >
                  결과 설명 다시 불러오기
                </button>
              )}
            </div>
          )}
          <div className="rc-causes-grid">
            <section className="rc-cause-panel" aria-label="위험 원인">
              <span className="rc-eyebrow">계산 결과 설명</span>
              <h3>무엇 때문에 달라졌나요?</h3>
              {data ? (
                <>
                  {verified && (
                    <>
                      {data.when && <p>{data.when}</p>}
                      {data.howMuch && <p>{data.howMuch}</p>}
                    </>
                  )}
                  {data.notice && <p>{data.notice}</p>}
                  {!verified && !data.notice && <p>검증된 설명이 아직 제공되지 않았어요.</p>}
                  {data.why.length ? (
                    <dl>
                      {data.why.map((cause, index) => (
                        <div key={index}>
                          <dt>{cause.label}</dt>
                          <dd>{formatWon(cause.impactAmount)}</dd>
                        </div>
                      ))}
                    </dl>
                  ) : (
                    <p>원인별 계산 근거가 아직 제공되지 않았어요.</p>
                  )}
                </>
              ) : (
                <p>설명이 도착하면 계산한 근거를 함께 보여드려요.</p>
              )}
            </section>
            <section className="rc-improvement-panel" aria-label="개선 방법">
              <span className="rc-eyebrow">개선 방법</span>
              <h3>이렇게 바꿔보면</h3>
              <p>
                {verified && data?.whatIf ? data.whatIf : '검증된 개선안이 아직 제공되지 않았어요.'}
              </p>
              <button className="rc-action" disabled type="button">
                개선안 확인
              </button>
            </section>
          </div>
          <section className="rc-contributions" aria-label="카드별 영향">
            <div className="rc-contribution-heading">
              <div>
                <h3>어느 카드 때문에 이렇게 됐나</h3>
                <p>카드별로 얼마나 달라지는지 아직 확인할 수 없어요.</p>
              </div>
            </div>
          </section>
        </section>
        <footer className="rc-report-footer">
          <div>
            <h3>이 결과는 무엇을 바탕으로 했나요?</h3>
            {data && (
              <details className="rc-evidence">
                <summary>계산에 사용한 자료와 조건 보기</summary>
                <p>자료 기준 {displayTime(data.basis.dataSyncedAt)}</p>
                {data.basis.assumptions.length ? (
                  data.basis.assumptions.map((line, index) => <p key={index}>{line}</p>)
                ) : (
                  <p>가정의 상세 근거가 아직 제공되지 않았어요.</p>
                )}
                {data.limitations.map((line, index) => (
                  <p key={index}>{line}</p>
                ))}
              </details>
            )}
            <p id="report-action-note">현재는 계획을 저장하거나 배치를 수정할 수 없어요.</p>
          </div>
          <button className="rc-action rc-primary" type="button" disabled>
            이 계획을 목표로 저장
          </button>
        </footer>
      </div>
    </div>
  )
}
