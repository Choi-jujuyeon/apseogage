import { useEffect, useRef, useState } from 'react'
import * as Dialog from '@radix-ui/react-dialog'
import { useQuery } from '@tanstack/react-query'
import { ApiError } from '@/shared/api/client'
import { useSession } from '@/features/auth'
import { businessApi, useSelectedBusiness } from '@/features/business'
import { transactionReviewApi } from './api'
import { PlannedCashFlows } from '@/features/planned-cashflows/PlannedCashFlows'
import { categoryLabels, transactionCategories } from './model'
import type {
  ClassificationRule,
  ClassificationScope,
  ListFilters,
  Scope,
  Transaction,
  UpdateInput,
} from './model'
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
  const [showPlanned, setShowPlanned] = useState(false)
  const scopeKey = scope ? `${scope.contextKey}:${scope.businessId}:${scope.storeId}` : null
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
                        <strong>{row.counterparty ?? row.memo ?? '거래처 정보 없음'}</strong>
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
              onReadback={reload}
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

function ClassifyDialog({
  scope,
  row,
  onClose,
  onReadback,
  onSaved,
}: {
  scope: Scope
  row: Transaction
  onClose: () => void
  onReadback: () => void
  onSaved: (notice: string) => void
}) {
  const [category, setCategory] = useState(row.category)
  const [excluded, setExcluded] = useState(row.excluded)
  const [reason, setReason] = useState<'PERSONAL' | 'INTERNAL_TRANSFER' | 'OTHER'>('PERSONAL')
  const [memo, setMemo] = useState(row.memo ?? '')
  const [categoryChanged, setCategoryChanged] = useState(false)
  const [excludedChanged, setExcludedChanged] = useState(false)
  const [memoChanged, setMemoChanged] = useState(false)
  const [preview, setPreview] = useState<ClassificationScope | null>(null)
  const [scopeError, setScopeError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const active = useRef(true)
  useEffect(() => {
    active.current = true
    return () => {
      active.current = false
    }
  }, [])
  const previewMerchant = () => {
    setScopeError(null)
    void transactionReviewApi
      .scope(scope, row.eventId)
      .then((result) => {
        if (active.current) setPreview(result)
      })
      .catch((e) => {
        if (active.current) setScopeError(message(e))
      })
  }
  const save = async (applyScope: 'THIS_ONLY' | 'SAME_MERCHANT') => {
    if (!categoryChanged && !excludedChanged && !memoChanged) {
      setNotice('변경할 내용을 선택해 주세요.')
      return
    }
    if (excludedChanged && excluded && !reason) {
      setNotice('분석 제외 사유를 선택해 주세요.')
      return
    }
    if (
      applyScope === 'SAME_MERCHANT' &&
      ((!categoryChanged && !excludedChanged) ||
        !preview ||
        preview.appliedScope !== 'SAME_MERCHANT')
    ) {
      setNotice('모두 변경하려면 분류 또는 분석 제외를 선택하고 대상을 확인해 주세요.')
      return
    }
    setSaving(true)
    setNotice(null)
    const input: UpdateInput = {
      applyScope,
      ...(categoryChanged || (applyScope === 'THIS_ONLY' && memoChanged) ? { category } : {}),
      ...(excludedChanged ? { excluded, ...(excluded ? { excludeReason: reason } : {}) } : {}),
      ...(memoChanged ? { memo } : {}),
      ...(applyScope === 'SAME_MERCHANT' && preview ? { scopeToken: preview.scopeToken } : {}),
    }
    try {
      const result = await transactionReviewApi.update(scope, row.eventId, input)
      if (active.current)
        onSaved(
          `${result.affectedTransactionCount}건을 저장했습니다.${result.twinRebuildRequired ? ' 분석 갱신이 필요합니다.' : ''}`,
        )
    } catch (e) {
      if (!active.current) return
      if (
        e instanceof ApiError &&
        e.status === 409 &&
        e.body.code === 'CLASSIFICATION_SCOPE_CHANGED'
      ) {
        setPreview(null)
        setNotice('적용 대상이 변경되었습니다. 대상을 다시 확인한 뒤 저장해 주세요.')
      } else if (e instanceof ApiError && e.status < 500) {
        setNotice(e.body.message)
      } else {
        onReadback()
        setNotice(
          '응답을 확인하지 못했습니다. 자동으로 다시 저장하지 않았습니다. 목록을 다시 조회해 저장 상태를 확인해 주세요.',
        )
      }
    } finally {
      if (active.current) setSaving(false)
    }
  }
  return (
    <Dialog.Root open onOpenChange={(open) => !open && onClose()}>
      <Dialog.Portal>
        <Dialog.Overlay className="tr-overlay" />
        <Dialog.Content className="tr-dialog" aria-describedby="tr-classify-help">
          <header className="tr-dialog-header">
            <Dialog.Title>거래 내역을 확인하고 분류해주세요</Dialog.Title>
            <Dialog.Close aria-label="닫기">✕</Dialog.Close>
          </header>
          <div className="tr-dialog-body">
            <p id="tr-classify-help" className="tr-help">
              정확한 분류는 더 정확한 분석과 미래 계획에 도움이 됩니다.
            </p>
            <strong>다음 거래처를 어떻게 분류할까요?</strong>
            <div className="tr-merchant">
              <span aria-hidden="true">{row.direction === 'OUT' ? '↗' : '↙'}</span>
              <div>
                <strong>{row.counterparty ?? '거래처 정보 없음'}</strong>
                <small>{row.memo ?? '선택한 거래'}</small>
              </div>
              <div className="tr-merchant-amount">
                <small>선택한 거래</small>
                <strong className={row.direction === 'OUT' ? 'tr-out' : 'tr-in'}>
                  {row.direction === 'OUT' ? '-' : '+'}
                  {row.amount.toLocaleString('ko-KR')}원
                </strong>
                <small>
                  {(row.occurredAt ?? row.expectedAt)?.slice(0, 10) ?? '날짜 정보 없음'}
                </small>
              </div>
            </div>
            <span className="tr-help">
              {row.direction === 'OUT' ? '나가는 돈 분류' : '들어오는 돈 분류'}
            </span>
            <div className="tr-category-options" role="group" aria-label="분류">
              {transactionCategories.map((value) => (
                <button
                  type="button"
                  key={value}
                  aria-pressed={category === value}
                  onClick={() => {
                    setCategory(value)
                    setCategoryChanged(true)
                  }}
                >
                  <span aria-hidden="true">{category === value ? '✓' : '○'}</span>
                  {categoryLabels[value]}
                </button>
              ))}
            </div>
            <label className="tr-check">
              <input
                type="checkbox"
                checked={excluded}
                onChange={(e) => {
                  setExcluded(e.target.checked)
                  setExcludedChanged(true)
                }}
              />{' '}
              분석에서 제외
            </label>
            {excluded && (
              <label>
                제외 사유{' '}
                <select
                  value={reason}
                  onChange={(e) => {
                    setReason(e.target.value as typeof reason)
                    setExcludedChanged(true)
                  }}
                >
                  <option value="PERSONAL">개인 거래</option>
                  <option value="INTERNAL_TRANSFER">내부 이체</option>
                  <option value="OTHER">기타</option>
                </select>
              </label>
            )}
            <label>
              메모 · 직접 입력{' '}
              <input
                maxLength={200}
                value={memo}
                placeholder="예: 배달 수수료, 세무 기장료"
                onChange={(e) => {
                  setMemo(e.target.value)
                  setMemoChanged(true)
                }}
              />
            </label>
            <div className="tr-scope">
              <button disabled={saving} onClick={previewMerchant}>
                같은 거래처 대상 확인
              </button>
              {scopeError && <p role="alert">{scopeError}</p>}
              {preview && (
                <div>
                  <p>
                    <strong>
                      {preview.appliedScope === 'SAME_MERCHANT'
                        ? `${preview.affectedTransactionCount}건에 적용`
                        : '이번 거래에만 적용'}
                    </strong>{' '}
                    · {preview.matchCondition.counterparty ?? '거래처 정보 없음'} ·{' '}
                    {preview.matchCondition.direction === 'IN' ? '유입' : '유출'} ·{' '}
                    {transactionTime(preview.matchCondition.periodFrom)} ~{' '}
                    {transactionTime(preview.matchCondition.periodTo)}
                  </p>
                  <ul>
                    {preview.sample.map((item) => (
                      <li key={item.transactionId}>
                        {transactionTime(item.occurredAt)} · {item.amount.toLocaleString('ko-KR')}원
                        · {item.category ? categoryLabels[item.category] : '미분류'}
                      </li>
                    ))}
                  </ul>
                </div>
              )}
            </div>
            {notice && <p role={notice.includes('저장') ? 'status' : 'alert'}>{notice}</p>}
          </div>
          <footer className="tr-dialog-actions">
            <button disabled={saving} onClick={() => void save('THIS_ONLY')}>
              이번 거래만 변경
            </button>
            <button
              className="tr-primary"
              disabled={saving || preview?.appliedScope !== 'SAME_MERCHANT'}
              onClick={() => void save('SAME_MERCHANT')}
            >
              모두 변경
            </button>
          </footer>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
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
