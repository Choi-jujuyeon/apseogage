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
/* 접힌 목록 안에서는 같은 달 거래가 줄줄이 붙는다. 프로토타입처럼 월.일만 쓴다. */
const shortDate = (value: string | null) =>
  value
    ? new Intl.DateTimeFormat('ko-KR', {
        timeZone: 'Asia/Seoul',
        month: '2-digit',
        day: '2-digit',
      })
        .format(new Date(value))
        .replace(/[.\s]+$/, '')
        .replace(/\.\s*/g, '.')
    : '—'
/* 거래처가 비어도 제공자 적요는 대부분 있다 (TX-01). 이름을 지어내지 않고
   counterparty -> description -> memo 순으로 있는 것을 쓴다. */
const counterpartyOf = (row: Transaction) =>
  row.counterparty ?? row.description ?? row.memo ?? '거래처 정보 없음'
const won = (value: number) => value.toLocaleString('ko-KR')
const signedWon = (direction: 'IN' | 'OUT', amount: number) =>
  `${direction === 'IN' ? '+' : '-'}${won(amount)}원`

/* 프로토타입은 화면 전체가 하나의 기본 조회다. 미분류는 위에서 먼저 처리하고
   분류된 거래는 아래 두 칸에 모인다 — 처음부터 미분류만 걸러 놓으면 아래가 늘 빈다. */
const defaults: ListFilters = { excluded: false, page: 0, size: 20 }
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

/* 같은 거래처·같은 분류끼리 묶는다. 합계와 건수는 **지금 조회한 목록**의 것이다 —
   서버는 거래처 단위 집계를 주지 않는다. 라벨에서도 그렇게 말한다 (S15P21A308-482). */
type Group = {
  key: string
  label: string
  category: Transaction['category']
  sourceType: string
  total: number
  rows: Transaction[]
}
function groupRows(rows: Transaction[]): Group[] {
  const groups = new Map<string, Group>()
  for (const row of rows) {
    const label = counterpartyOf(row)
    const key = `${label}|${row.category}`
    const found = groups.get(key)
    if (found) {
      found.total += row.amount
      found.rows.push(row)
    } else
      groups.set(key, {
        key,
        label,
        category: row.category,
        sourceType: row.sourceType,
        total: row.amount,
        rows: [row],
      })
  }
  return [...groups.values()].sort((a, b) => b.total - a.total)
}

export function PrototypeTransactionReview({
  onBack,
  onDashboard,
  onRecurring,
}: {
  onBack?: () => void
  onDashboard?: () => void
  onRecurring?: () => void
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
      onDashboard={onDashboard}
      onRecurring={onRecurring}
    />
  )
}

type ReviewProps = {
  scope?: Scope
  scopeLoading?: boolean
  scopeError?: unknown
  onBack?: () => void
  onDashboard?: () => void
  onRecurring?: () => void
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
  onDashboard,
  onRecurring,
}: ReviewProps) {
  const [filters, setFilters] = useState(defaults)
  const [selected, setSelected] = useState<{ row: Transaction; scopeKey: string } | null>(null)
  const [refresh, setRefresh] = useState(0)
  const [savedNotice, setSavedNotice] = useState<string | null>(null)
  const [readbackError, setReadbackError] = useState<string | null>(null)
  const [showPlanned, setShowPlanned] = useState(false)
  const [openGroup, setOpenGroup] = useState<string | null>(null)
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
  const open = (row: Transaction) => setSelected({ row, scopeKey: scopeKey as string })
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
  const rows = list.data?.content ?? []
  /* 미분류는 위 블록에서만 다룬다 — 아래 두 칸에 또 나오면 같은 거래가 두 번 보인다. */
  const unclassified = rows.filter((row) => row.category === 'UNKNOWN')
  const classified = rows.filter((row) => row.category !== 'UNKNOWN')
  const totalPages = list.data ? Math.max(1, list.data.page.totalPages) : 1
  return (
    <section className="tr" aria-label="거래 확인">
      <header className="tr-head">
        <div className="tr-head-copy">
          <h2>분류한 거래 확인하기</h2>
          <p>AI가 같은 성격끼리 분류했어요. 틀린 게 있으면 지금 고쳐주세요.</p>
        </div>
        <div className="tr-actions">
          <button type="button" className="tr-btn" onClick={onBack}>
            ‹ 뒤로가기
          </button>
          {scope && (
            <button type="button" className="tr-btn" onClick={() => setShowPlanned(true)}>
              예정 수입·지출 관리
            </button>
          )}
          {onDashboard && (
            <button type="button" className="tr-btn tr-btn-primary" onClick={onDashboard}>
              대시보드로 가기 ›
            </button>
          )}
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
            <button type="button" className="tr-btn" onClick={reload}>
              다시 조회
            </button>
          </div>
          {list.isFetching && (
            <p role="status" className="tr-notice">
              거래를 불러오는 중입니다.
            </p>
          )}
          {list.error && (
            <p role="alert" className="tr-notice">
              {message(list.error)}{' '}
              <button type="button" className="tr-btn tr-btn-sm" onClick={reload}>
                다시 시도
              </button>
            </p>
          )}
          {savedNotice && (
            <p role="status" className="tr-notice">
              {savedNotice}
            </p>
          )}
          {readbackError && (
            <p role="alert" className="tr-notice">
              {readbackError}
            </p>
          )}
          {list.data && (
            <>
              <div className="tr-kpis">
                <div>
                  <span>들어온 돈</span>
                  <strong className="tr-in">{won(list.data.summary.totalIn)}원</strong>
                </div>
                <div>
                  <span>나간 돈</span>
                  <strong className="tr-out">{won(list.data.summary.totalOut)}원</strong>
                </div>
                <div>
                  <span>미분류</span>
                  <strong>{list.data.summary.unclassifiedCount}건</strong>
                </div>
              </div>
              {unclassified.length > 0 && (
                <section className="tr-priority" aria-label="먼저 확인할 거래">
                  <p className="tr-priority-head">
                    <strong>먼저 확인해주세요</strong>
                    <span className="tr-count">{list.data.summary.unclassifiedCount}</span>
                  </p>
                  {unclassified.map((row) => (
                    <div className="tr-priority-row" key={row.eventId}>
                      <span className="tr-priority-copy">
                        <strong>{counterpartyOf(row)}</strong>
                        <small>
                          {transactionTime(row.occurredAt ?? row.expectedAt)} ·{' '}
                          {sourceTypeLabel(row.sourceType)} · {eventTypeLabel(row.eventType)}
                        </small>
                      </span>
                      {row.excluded && <em className="tr-flag">분석 제외</em>}
                      <span className={`tr-money ${row.direction === 'IN' ? 'tr-in' : 'tr-out'}`}>
                        {signedWon(row.direction, row.amount)}
                      </span>
                      <button type="button" className="tr-btn tr-btn-sm" onClick={() => open(row)}>
                        분류하기
                      </button>
                    </div>
                  ))}
                  {list.data.summary.unclassifiedCount > unclassified.length &&
                    filters.classification !== 'UNCLASSIFIED' && (
                      <button
                        type="button"
                        className="tr-link tr-link-brand"
                        onClick={() =>
                          setFilters((f) => ({ ...f, classification: 'UNCLASSIFIED', page: 0 }))
                        }
                      >
                        미분류 {list.data.summary.unclassifiedCount}건 모두 보기 ›
                      </button>
                    )}
                </section>
              )}
              {rows.length === 0 ? (
                <p className="tr-notice">현재 조건에 해당하는 거래가 없습니다.</p>
              ) : (
                classified.length > 0 && (
                  <div className="tr-columns">
                    {(
                      [
                        ['들어오는 돈', 'IN'],
                        ['나가는 돈', 'OUT'],
                      ] as const
                    ).map(([title, direction]) => {
                      const groups = groupRows(
                        classified.filter((row) => row.direction === direction),
                      )
                      return (
                        <div
                          className={`tr-column ${direction === 'IN' ? 'tr-column-in' : 'tr-column-out'}`}
                          key={direction}
                        >
                          <h3>
                            {title}
                            <span>{groups.length}</span>
                          </h3>
                          {groups.map((group) => {
                            const expanded = openGroup === group.key
                            return (
                              <div className="tr-group" key={group.key}>
                                <button
                                  type="button"
                                  className="tr-group-head"
                                  aria-expanded={expanded}
                                  onClick={() => setOpenGroup(expanded ? null : group.key)}
                                >
                                  <span className="tr-group-copy">
                                    <strong>{group.label}</strong>
                                    <small>
                                      {categoryLabels[group.category]} · 이 목록 {group.rows.length}
                                      건 · {sourceTypeLabel(group.sourceType)}
                                    </small>
                                  </span>
                                  <span
                                    className={`tr-money ${direction === 'IN' ? 'tr-in' : 'tr-out'}`}
                                  >
                                    {signedWon(direction, group.total)}
                                  </span>
                                  <span className="tr-chevron" aria-hidden="true">
                                    ⌄
                                  </span>
                                </button>
                                {expanded && (
                                  <div className="tr-group-body">
                                    {group.rows.map((row) => (
                                      <div className="tr-txn" key={row.eventId}>
                                        <span className="tr-txn-date">
                                          {shortDate(row.occurredAt ?? row.expectedAt)}
                                        </span>
                                        <span className="tr-txn-name">
                                          {row.memo ?? eventTypeLabel(row.eventType)}
                                        </span>
                                        {row.excluded && <em className="tr-flag">분석 제외</em>}
                                        <span className="tr-txn-amount">
                                          {signedWon(row.direction, row.amount)}
                                        </span>
                                        <button
                                          type="button"
                                          className="tr-link"
                                          onClick={() => open(row)}
                                        >
                                          수정
                                        </button>
                                      </div>
                                    ))}
                                  </div>
                                )}
                              </div>
                            )
                          })}
                          <span className="tr-column-end" />
                        </div>
                      )
                    })}
                  </div>
                )
              )}
              {totalPages > 1 && (
                <div className="tr-pages">
                  <button
                    type="button"
                    className="tr-btn tr-btn-sm"
                    disabled={filters.page === 0}
                    onClick={() => setFilters((f) => ({ ...f, page: f.page - 1 }))}
                  >
                    ‹ 이전
                  </button>
                  <span>
                    {list.data.page.number + 1} / {totalPages}
                  </span>
                  <button
                    type="button"
                    className="tr-btn tr-btn-sm"
                    disabled={!list.data.page.hasNext}
                    onClick={() => setFilters((f) => ({ ...f, page: f.page + 1 }))}
                  >
                    다음 ›
                  </button>
                </div>
              )}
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
            onRecurring={onRecurring}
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
  onRecurring,
  onChanged,
}: {
  scope: Scope
  refresh: number
  onRecurring?: () => void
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
  const totalPages = rules.data ? Math.max(1, rules.data.page.totalPages) : 1
  return (
    <section className="tr-rules">
      <div className="tr-rules-head">
        <h3>분류 규칙</h3>
        {onRecurring && (
          <button type="button" className="tr-btn tr-btn-primary" onClick={onRecurring}>
            반복 후보 확인하기 ›
          </button>
        )}
      </div>
      <p className="tr-help">
        같은 거래처 전체를 바꿀 때 규칙이 만들어져요. 되돌리면 그 뒤에 직접 고친 거래는 그대로
        둡니다.
      </p>
      {rules.error && (
        <p role="alert" className="tr-alert">
          {message(rules.error)}
        </p>
      )}
      {notice && (
        <p role="status" className="tr-notice">
          {notice}
        </p>
      )}
      {rules.data?.content.map((rule) => (
        <div className="tr-rule" key={rule.ruleId}>
          <span className="tr-rule-copy">
            <strong>{rule.counterpartyPattern ?? '거래처 정보 없음'}</strong>
            <small>
              {rule.category ? categoryLabels[rule.category] : '분류 없음'} · {rule.appliedCount}건
              적용{rule.excluded ? ' · 분석 제외' : ''}
            </small>
          </span>
          {!rule.revertible && <small className="tr-rule-locked">되돌릴 수 없음</small>}
          <button
            type="button"
            className="tr-btn tr-btn-sm"
            disabled={!rule.revertible || !!pendingRule}
            title={!rule.revertible ? '이 규칙은 되돌릴 수 없습니다.' : undefined}
            onClick={() => revert(rule)}
          >
            되돌리기
          </button>
        </div>
      ))}
      {rules.data && rules.data.content.length === 0 && (
        <p className="tr-empty">아직 만들어진 분류 규칙이 없습니다.</p>
      )}
      {rules.data && totalPages > 1 && (
        <div className="tr-pages">
          <button
            type="button"
            className="tr-btn tr-btn-sm"
            disabled={page === 0}
            onClick={() => setPage((n) => n - 1)}
          >
            ‹ 이전
          </button>
          <span>
            {rules.data.page.number + 1} / {totalPages}
          </span>
          <button
            type="button"
            className="tr-btn tr-btn-sm"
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
