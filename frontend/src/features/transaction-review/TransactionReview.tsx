import { useEffect, useRef, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { ApiError } from '@/shared/api/client'
import { useSession } from '@/features/auth'
import { businessApi, useSelectedBusiness } from '@/features/business'
import { transactionReviewApi } from './api'
import { ClassifyDialog } from './ClassifyDialog'
import { PlannedCashFlows } from '@/features/planned-cashflows/PlannedCashFlows'
import { categoryLabels } from './model'
import type { ClassificationRule, ListFilters, Scope, Transaction } from './model'
import './transaction-review.css'

const transactionTime = (value: string | null) =>
  value
    ? new Intl.DateTimeFormat('ko-KR', {
        timeZone: 'Asia/Seoul',
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
        hour12: false,
      }).format(new Date(value))
    : '날짜 정보 없음'

const defaults: ListFilters = { classification: 'UNCLASSIFIED', excluded: false, page: 0, size: 20 }
const message = (error: unknown) =>
  error instanceof ApiError
    ? error.body.message
    : error instanceof Error
      ? error.message
      : '거래 정보를 다시 확인해 주세요.'
const eventTypeLabel = (value: string) =>
  ({
    BANK_TRANSACTION: '계좌 거래',
    POS_SALE: 'POS 매출',
    SETTLEMENT: '정산',
    PAYROLL: '급여',
    RENT: '임대료',
    UTILITY: '공과금',
    MATERIAL: '식자재',
    LOAN_REPAYMENT: '대출 상환',
    TAX: '세금',
    EQUIPMENT: '장비',
    INTERNAL_TRANSFER: '내부 이체',
    OWNER_INJECTION: '사장님 입금',
    OWNER_WITHDRAWAL: '사장님 출금',
    USER_PLANNED: '사용자 예정',
  })[value] ?? value
const sourceTypeLabel = (value: string) =>
  ({
    BANK: '계좌',
    POS: 'POS',
    SETTLEMENT_FILE: '정산 파일',
    LOAN: '대출',
    USER: '사용자 입력',
    SCENARIO: '시나리오',
  })[value] ?? value

export function PrototypeTransactionReview({
  onBack,
  onRecurring,
  onSettlement,
}: {
  onBack?: () => void
  onRecurring?: () => void
  onSettlement?: () => void
}) {
  const userId = useSession((s) => s.user?.userId)
  const authenticated = useSession((s) => !!s.accessToken)
  const businessId = useSelectedBusiness((s) => s.businessId)
  const businesses = useQuery({
    queryKey: ['transaction-review-businesses', userId, businessId],
    queryFn: ({ signal }) => businessApi.listAll(signal),
    enabled: authenticated && !!userId && !!businessId,
    retry: false,
    staleTime: 0,
  })
  const storeId = businesses.data?.content.find((b) => b.businessId === businessId)?.primaryStoreId
  const scope =
    authenticated && userId && businessId && storeId && !businesses.isFetching && !businesses.error
      ? { businessId, storeId, contextKey: userId }
      : undefined
  return (
    <TransactionReview
      scope={scope}
      scopeLoading={businesses.isFetching}
      scopeError={businesses.error}
      onBack={onBack}
      onRecurring={onRecurring}
      onSettlement={onSettlement}
    />
  )
}

type ReviewProps = {
  scope?: Scope
  scopeLoading?: boolean
  scopeError?: unknown
  onBack?: () => void
  onRecurring?: () => void
  onSettlement?: () => void
}
export function TransactionReview(props: ReviewProps) {
  const scope = props.scope
  return (
    <ScopedTransactionReview
      key={scope ? `${scope.contextKey}:${scope.businessId}:${scope.storeId}` : 'no-scope'}
      {...props}
    />
  )
}
function ScopedTransactionReview({
  scope,
  scopeLoading = false,
  scopeError,
  onBack,
  onRecurring,
  onSettlement,
}: ReviewProps) {
  const [filters, setFilters] = useState(defaults)
  const [selected, setSelected] = useState<{ row: Transaction; scopeKey: string } | null>(null)
  const [refresh, setRefresh] = useState(0)
  const [savedNotice, setSavedNotice] = useState<string | null>(null)
  const [readbackError, setReadbackError] = useState<string | null>(null)
  const [showPlanned, setShowPlanned] = useState(false)
  const scopeKey = scope ? `${scope.contextKey}:${scope.businessId}:${scope.storeId}` : null
  const viewActive = useRef(true)
  useEffect(() => {
    viewActive.current = true
    return () => {
      viewActive.current = false
    }
  }, [])
  const list = useQuery({
    queryKey: ['transaction-review-list', scopeKey, filters, refresh],
    queryFn: ({ signal }) => transactionReviewApi.list(scope as Scope, filters, signal),
    enabled: !!scope,
    retry: false,
    staleTime: 0,
  })
  const reload = () => setRefresh((n) => n + 1)
  if (scope && showPlanned)
    return (
      <PlannedCashFlows
        scope={scope}
        onBack={() => {
          reload()
          setShowPlanned(false)
        }}
      />
    )
  return (
    <section className="tr" aria-label="거래 확인">
      <header className="tr-header">
        <div>
          <h2>분류한 거래 확인하기</h2>
          <p>실제 거래를 확인하고 분류하거나 분석에서 제외할 수 있어요.</p>
        </div>
        <div className="tr-actions">
          <button onClick={onBack}>‹ 뒤로가기</button>
          <button onClick={onRecurring}>반복 후보 확인하기 ›</button>
          {scope && <button onClick={() => setShowPlanned(true)}>예정 수입·지출 관리</button>}
          {onSettlement && <button onClick={onSettlement}>정산·입금 대사 확인 ›</button>}
        </div>
      </header>
      {scopeLoading && (
        <p role="status" className="tr-notice">
          선택한 가게의 매장 정보를 확인하고 있습니다.
        </p>
      )}
      {!!scopeError && (
        <p role="alert" className="tr-notice">
          {message(scopeError)}
        </p>
      )}
      {!scope && !scopeLoading && !scopeError && (
        <p className="tr-notice">
          로그인하고 분석할 가게를 선택하면 실제 거래를 확인할 수 있습니다. 아직 거래를 조회하거나
          저장하지 않았습니다.
        </p>
      )}
      {scope && (
        <>
          <div className="tr-filter">
            <label>
              분류 상태{' '}
              <select
                value={filters.classification ?? ''}
                onChange={(e) =>
                  setFilters((f) => ({
                    ...f,
                    classification: e.target.value
                      ? (e.target.value as ListFilters['classification'])
                      : undefined,
                    page: 0,
                  }))
                }
              >
                <option value="">전체</option>
                <option value="UNCLASSIFIED">미분류</option>
                <option value="NEEDS_REVIEW">확인 필요</option>
                <option value="CONFIRMED">확정</option>
              </select>
            </label>
            <label>
              분석 제외{' '}
              <select
                value={String(filters.excluded)}
                onChange={(e) =>
                  setFilters((f) => ({ ...f, excluded: e.target.value === 'true', page: 0 }))
                }
              >
                <option value="false">제외 거래 숨김</option>
                <option value="true">제외 거래 포함</option>
              </select>
            </label>
            <label>
              검색{' '}
              <input
                value={filters.keyword ?? ''}
                onChange={(e) =>
                  setFilters((f) => ({ ...f, keyword: e.target.value || undefined, page: 0 }))
                }
              />
            </label>
            <button onClick={reload}>다시 조회</button>
          </div>
          {list.isFetching && (
            <p role="status" className="tr-notice">
              거래를 불러오는 중입니다.
            </p>
          )}
          {list.error && (
            <p role="alert" className="tr-notice">
              {message(list.error)} <button onClick={reload}>다시 시도</button>
            </p>
          )}
          {savedNotice && (
            <p role="status" className="tr-notice">
              {savedNotice}
            </p>
          )}
          {readbackError && <p role="alert" className="tr-notice">{readbackError}</p>}
          {list.data && (
            <>
              <div className="tr-summary">
                <span>유입 {list.data.summary.totalIn.toLocaleString('ko-KR')}원</span>
                <span>유출 {list.data.summary.totalOut.toLocaleString('ko-KR')}원</span>
                <span>미분류 {list.data.summary.unclassifiedCount}건</span>
              </div>
              <div className="tr-list">
                {list.data.content.length === 0 ? (
                  <p className="tr-notice">현재 조건에 해당하는 거래가 없습니다.</p>
                ) : (
                  list.data.content.map((row) => (
                    <article className="tr-row" key={row.eventId}>
                      <div>
                        <strong>{row.counterparty ?? row.description ?? row.memo ?? '거래처 정보 없음'}</strong>
                        <p>
                          {transactionTime(row.occurredAt ?? row.expectedAt)} ·{' '}
                          {sourceTypeLabel(row.sourceType)} · {eventTypeLabel(row.eventType)}
                        </p>
                      </div>
                      <div className={row.direction === 'IN' ? 'tr-in' : 'tr-out'}>
                        {row.direction === 'IN' ? '+' : '-'}
                        {row.amount.toLocaleString('ko-KR')}원
                      </div>
                      <div>
                        <span>{categoryLabels[row.category]}</span>
                        {row.excluded && <em>분석 제외</em>}
                      </div>
                      <button onClick={() => setSelected({ row, scopeKey: scopeKey as string })}>
                        수정
                      </button>
                    </article>
                  ))
                )}
              </div>
              <div className="tr-pages">
                <button
                  disabled={filters.page === 0}
                  onClick={() => setFilters((f) => ({ ...f, page: f.page - 1 }))}
                >
                  ‹ 이전
                </button>
                <span>
                  {list.data.page.number + 1} / {Math.max(1, list.data.page.totalPages)}
                </span>
                <button
                  disabled={!list.data.page.hasNext}
                  onClick={() => setFilters((f) => ({ ...f, page: f.page + 1 }))}
                >
                  다음 ›
                </button>
              </div>
            </>
          )}
          {selected && selected.scopeKey === scopeKey && (
            <ClassifyDialog
              key={scopeKey}
              scope={scope}
              row={selected.row}
              onClose={() => setSelected(null)}
              onUncertain={(eventId) => {
                setSelected(null)
                setSavedNotice(
                  '응답을 확인하지 못했습니다. 자동 재전송하지 않고 거래와 목록을 다시 확인합니다.',
                )
                setReadbackError(null)
                reload()
                void transactionReviewApi.exact(scope, eventId).catch((error) => {
                  if (viewActive.current)
                    setReadbackError(
                      `저장 응답 이후 거래를 다시 확인하지 못했습니다. ${message(error)}`,
                    )
                })
              }}
              onSaved={(notice) => {
                setSelected(null)
                setSavedNotice(notice)
                reload()
              }}
            />
          )}
          <Rules
            scope={scope}
            refresh={refresh}
            onChanged={() => {
              setSavedNotice(null)
              reload()
            }}
          />
        </>
      )}
    </section>
  )
}

function Rules({
  scope,
  refresh,
  onChanged,
}: {
  scope: Scope
  refresh: number
  onChanged: () => void
}) {
  const [notice, setNotice] = useState<string | null>(null)
  const [pendingRule, setPendingRule] = useState<string | null>(null)
  const [page, setPage] = useState(0)
  const active = useRef(true)
  useEffect(() => {
    active.current = true
    return () => {
      active.current = false
    }
  }, [])
  const rules = useQuery({
    queryKey: [
      'transaction-review-rules',
      scope.contextKey,
      scope.businessId,
      scope.storeId,
      page,
      refresh,
    ],
    queryFn: ({ signal }) => transactionReviewApi.rules(scope, page, signal),
    retry: false,
    staleTime: 0,
  })
  const revert = async (rule: ClassificationRule) => {
    if (pendingRule) return
    setPendingRule(rule.ruleId)
    try {
      const result = await transactionReviewApi.revert(scope, rule)
      if (!active.current) return
      setNotice(
        `${result.revertedCount}건을 되돌렸고 ${result.skippedCount}건은 이후 수정되어 유지됩니다.${result.twinRebuildRequired ? ' 분석 갱신이 필요합니다.' : ''}`,
      )
      onChanged()
    } catch (error) {
      if (!active.current) return
      if (error instanceof ApiError && error.status < 500) setNotice(message(error))
      else {
        onChanged()
        setNotice(
          '되돌리기 응답을 확인하지 못했습니다. 목록을 다시 조회해 현재 상태를 확인해 주세요.',
        )
      }
    } finally {
      if (active.current) setPendingRule(null)
    }
  }
  return (
    <section className="tr-rules">
      <h3>분류 규칙</h3>
      {rules.error && <p role="alert">{message(rules.error)}</p>}
      {notice && <p role="status">{notice}</p>}
      {rules.data?.content.map((rule) => (
        <div key={rule.ruleId}>
          <span>
            {rule.counterpartyPattern ?? '거래처 정보 없음'} ·{' '}
            {rule.category ? categoryLabels[rule.category] : '분류 없음'} · {rule.appliedCount}건
          </span>
          <button
            disabled={!rule.revertible || !!pendingRule}
            title={!rule.revertible ? '이 규칙은 되돌릴 수 없습니다.' : undefined}
            onClick={() => revert(rule)}
          >
            되돌리기
          </button>
          {!rule.revertible && <small> 되돌릴 수 없음</small>}
        </div>
      ))}
      {rules.data && (
        <div className="tr-pages">
          <button disabled={page === 0} onClick={() => setPage((n) => n - 1)}>
            ‹ 이전
          </button>
          <span>
            {rules.data.page.number + 1} / {Math.max(1, rules.data.page.totalPages)}
          </span>
          <button
            disabled={
              !rules.data.page.hasNext && rules.data.page.number + 1 >= rules.data.page.totalPages
            }
            onClick={() => setPage((n) => n + 1)}
          >
            다음 ›
          </button>
        </div>
      )}
    </section>
  )
}
