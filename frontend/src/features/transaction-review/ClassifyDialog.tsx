import { useEffect, useRef, useState } from 'react'
import * as Dialog from '@radix-ui/react-dialog'
import { ApiError } from '@/shared/api/client'
import { transactionReviewApi } from './api'
import type { ClassificationProposal } from './api'
import { categoryLabels, transactionCategories } from './model'
import type {
  ClassificationScope,
  Scope,
  Transaction,
  TransactionCategory,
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

const errorMessage = (error: unknown) =>
  error instanceof ApiError
    ? error.body.message
    : error instanceof Error
      ? error.message
      : '거래 정보를 다시 확인해 주세요.'

/* 프로토타입 v7 의 픽셀 아이콘. public/assets/images 에 있는 것만 쓴다 —
   없는 파일을 가리켜 깨진 이미지를 내보내지 않는다. */
const categoryIcon: Record<TransactionCategory, string> = {
  SALES: 'revenue',
  MATERIAL_COST: 'machine',
  PAYROLL: 'hire',
  FIXED_OPEX: 'loan',
  VARIABLE_OPEX: 'shock',
  FACILITY: 'machine',
  FINANCE_COST: 'loan',
  DEBT_PRINCIPAL: 'loan',
  FINANCE_INCOME: 'revenue',
  TAX_ETC: 'shock',
  INTERNAL_TRANSFER: 'settlement',
  OWNER_INJECTION: 'settlement',
  OWNER_WITHDRAWAL: 'ads',
  UNKNOWN: 'shock',
}
const PxIcon = ({ name, size = 14 }: { name: string; size?: number }) => (
  <img
    className="tr-px"
    src={`/assets/images/icon-${name}.png`}
    width={size}
    height={size}
    alt=""
  />
)

/* 프로토타입은 방향에 맞는 분류만 먼저 보여준다 — '나가는 돈 분류' 아래에 매출이 있으면
   고르라는 말이 안 된다. 나머지 분류는 '다른 분류'로 펼쳐서 그대로 고를 수 있다.
   무엇 하나 빼지 않는다 — 빼면 그 분류로 고칠 길이 사라진다 (S15P21A308-482). */
const primaryCategories: Record<'IN' | 'OUT', TransactionCategory[]> = {
  OUT: ['MATERIAL_COST', 'PAYROLL', 'FIXED_OPEX', 'DEBT_PRINCIPAL', 'VARIABLE_OPEX'],
  IN: ['SALES', 'OWNER_INJECTION', 'FINANCE_INCOME', 'TAX_ETC', 'INTERNAL_TRANSFER'],
}

export function ClassifyDialog({
  scope,
  row,
  onClose,
  onUncertain,
  onSaved,
}: {
  scope: Scope
  row: Transaction
  onClose: () => void
  onUncertain: (eventId: string) => void | Promise<void>
  onSaved: (notice: string) => void
}) {
  const [proposal, setProposal] = useState<ClassificationProposal | null>(null)
  const [suggesting, setSuggesting] = useState(false)
  const [suggestionError, setSuggestionError] = useState<string | null>(null)
  const suggestionPending = useRef(false)
  const suggestionEpoch = useRef(0)
  const [category, setCategory] = useState(row.category)
  const [excluded, setExcluded] = useState(row.excluded)
  const [reason, setReason] = useState<'PERSONAL' | 'INTERNAL_TRANSFER' | 'OTHER'>('PERSONAL')
  const [memo, setMemo] = useState(row.memo ?? '')
  const [oneTime, setOneTime] = useState(row.oneTime)
  const [categoryChanged, setCategoryChanged] = useState(false)
  const [excludedChanged, setExcludedChanged] = useState(false)
  const [memoChanged, setMemoChanged] = useState(false)
  const [showAll, setShowAll] = useState(false)
  const [preview, setPreview] = useState<ClassificationScope | null>(null)
  const [scopeError, setScopeError] = useState<string | null>(null)
  const [previewing, setPreviewing] = useState(false)
  const [saving, setSaving] = useState(false)
  const [notice, setNotice] = useState<string | null>(null)
  const active = useRef(true)
  const previewPending = useRef(false)
  const savePending = useRef(false)
  const previewEpoch = useRef(0)
  const saveEpoch = useRef(0)
  const oneTimeChanged = oneTime !== row.oneTime
  const isOut = row.direction === 'OUT'
  /* 지금 붙어 있는 분류는 방향과 안 맞더라도, 미분류라도 늘 보여준다 — 무엇이 골라져
     있는지는 펼치지 않아도 보여야 한다. */
  const primary = primaryCategories[row.direction].includes(category)
    ? primaryCategories[row.direction]
    : [...primaryCategories[row.direction], category]
  const shown = showAll ? transactionCategories : primary

  useEffect(() => {
    active.current = true
    return () => {
      active.current = false
      suggestionEpoch.current += 1
      previewEpoch.current += 1
      saveEpoch.current += 1
      previewPending.current = false
      savePending.current = false
    }
  }, [])

  const suggest = async () => {
    if (suggestionPending.current || savePending.current) return
    suggestionPending.current = true
    const request = ++suggestionEpoch.current
    setSuggesting(true)
    setProposal(null)
    setSuggestionError(null)
    try {
      const result = await transactionReviewApi.suggest(scope, row.eventId)
      if (active.current && request === suggestionEpoch.current) setProposal(result)
    } catch (error) {
      if (active.current && request === suggestionEpoch.current)
        setSuggestionError(errorMessage(error))
    } finally {
      if (request === suggestionEpoch.current) {
        suggestionPending.current = false
        if (active.current) setSuggesting(false)
      }
    }
  }

  const previewMerchant = async () => {
    if (previewPending.current || savePending.current) return
    previewPending.current = true
    const request = ++previewEpoch.current
    setPreview(null)
    setPreviewing(true)
    setScopeError(null)
    try {
      const result = await transactionReviewApi.scope(scope, row.eventId)
      if (active.current && request === previewEpoch.current) setPreview(result)
    } catch (error) {
      if (active.current && request === previewEpoch.current) setScopeError(errorMessage(error))
    } finally {
      if (request === previewEpoch.current) {
        previewPending.current = false
        if (active.current) setPreviewing(false)
      }
    }
  }

  const save = async (applyScope: 'THIS_ONLY' | 'SAME_MERCHANT') => {
    if (savePending.current || (applyScope === 'SAME_MERCHANT' && previewPending.current)) return
    if (!categoryChanged && !excludedChanged && !memoChanged && !oneTimeChanged) {
      setNotice('변경할 내용을 선택해 주세요.')
      return
    }
    if (excludedChanged && excluded && !reason) {
      setNotice('분석 제외 사유를 선택해 주세요.')
      return
    }
    if (applyScope === 'SAME_MERCHANT' && oneTimeChanged) {
      setNotice('일회성 여부는 이번 거래에만 저장할 수 있습니다.')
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
    suggestionEpoch.current += 1
    suggestionPending.current = false
    setSuggesting(false)
    setProposal(null)
    savePending.current = true
    const request = ++saveEpoch.current
    setSaving(true)
    setNotice(null)
    const input: UpdateInput = {
      applyScope,
      ...(categoryChanged || (applyScope === 'THIS_ONLY' && memoChanged) ? { category } : {}),
      ...(excludedChanged ? { excluded, ...(excluded ? { excludeReason: reason } : {}) } : {}),
      ...(memoChanged ? { memo } : {}),
      ...(oneTimeChanged ? { oneTime } : {}),
      ...(applyScope === 'SAME_MERCHANT' && preview ? { scopeToken: preview.scopeToken } : {}),
    }
    try {
      const result = await transactionReviewApi.update(scope, row.eventId, input)
      if (active.current && request === saveEpoch.current)
        onSaved(
          `${result.affectedTransactionCount}건을 저장했습니다.${result.twinRebuildRequired ? ' 분석 갱신이 필요합니다.' : ''}`,
        )
    } catch (error) {
      if (!active.current || request !== saveEpoch.current) return
      if (
        error instanceof ApiError &&
        error.status === 409 &&
        error.body.code === 'CLASSIFICATION_SCOPE_CHANGED'
      ) {
        previewEpoch.current += 1
        previewPending.current = false
        setPreviewing(false)
        setPreview(null)
        setNotice('적용 대상이 변경되었습니다. 대상을 다시 확인한 뒤 저장해 주세요.')
      } else if (error instanceof ApiError && error.status < 500) {
        setNotice(error.body.message)
      } else {
        await onUncertain(row.eventId)
      }
    } finally {
      if (request === saveEpoch.current) {
        savePending.current = false
        if (active.current) setSaving(false)
      }
    }
  }

  const merchantBlocked =
    saving || previewing || oneTimeChanged || preview?.appliedScope !== 'SAME_MERCHANT'
  const merchantReason = oneTimeChanged
    ? '일회성 여부는 이번 거래에만 저장할 수 있습니다.'
    : preview?.appliedScope !== 'SAME_MERCHANT'
      ? '같은 거래처 대상 확인을 먼저 눌러 주세요.'
      : undefined

  return (
    <Dialog.Root open onOpenChange={(open) => !open && !saving && onClose()}>
      <Dialog.Portal>
        {/* prototype-dialog-overlay 는 앱 공통 규칙(포커스 링 · 모션 줄이기 · 좁은 화면 여백)이
            걸리는 자리다. 이 모달만 빠져 있으면 다른 모달과 다르게 동작한다. */}
        <Dialog.Overlay className="tr-overlay prototype-dialog-overlay" />
        <Dialog.Content
          className="tr-dialog prototype-dialog-content"
          aria-describedby="tr-classify-help"
          onEscapeKeyDown={(event) => saving && event.preventDefault()}
          onPointerDownOutside={(event) => saving && event.preventDefault()}
        >
          <header className="tr-dialog-header">
            <Dialog.Title>거래 내역을 확인하고 분류해주세요</Dialog.Title>
            <Dialog.Close disabled={saving} aria-label="닫기">
              ✕
            </Dialog.Close>
          </header>
          <div className="tr-dialog-body">
            <p id="tr-classify-help" className="tr-help">
              정확한 분류는 더 정확한 분석과 미래 계획에 도움이 됩니다.
            </p>
            <h3>다음 거래처를 어떻게 분류할까요?</h3>
            <div className="tr-merchant">
              <PxIcon name={isOut ? 'loan' : 'settlement'} size={22} />
              <div>
                <strong>{row.counterparty ?? row.description ?? '거래처 정보 없음'}</strong>
                <small>
                  {transactionTime(row.occurredAt ?? row.expectedAt)} ·{' '}
                  {categoryLabels[row.category]}
                  {row.excluded ? ' · 분석 제외' : ''}
                </small>
                {/* 어느 거래를 고치는지는 메모·적요로 갈린다 — 반복 후보에서 열 때는
                    후보가 아니라 근거 거래를 보고 있다는 표시가 된다 (RECUR-04).
                    거래처가 비어 적요가 제목으로 올라갔으면 여기서 또 적지 않는다. */}
                {(row.memo ?? (row.counterparty ? row.description : null)) && (
                  <small>{row.memo ?? row.description}</small>
                )}
              </div>
              <div className="tr-merchant-amount">
                <small>선택한 거래</small>
                <strong className={isOut ? 'tr-out' : 'tr-in'}>
                  {isOut ? '-' : '+'}
                  {row.amount.toLocaleString('ko-KR')}원
                </strong>
              </div>
            </div>
            {/* 제안은 보여 주기만 한다. 고르고 변경 버튼을 눌러야 저장이다 (TX-11). */}
            {row.status === 'OBSERVED' &&
              !row.excluded &&
              ['BANK_TRANSACTION', 'POS_SALE'].includes(row.eventType) && (
                <section className="tr-suggest" aria-label="분류 제안">
                  <div className="tr-suggest-head">
                    <h3>분류 제안</h3>
                    <button
                      type="button"
                      className="tr-btn tr-btn-sm"
                      disabled={saving || suggesting}
                      onClick={() => void suggest()}
                    >
                      {suggesting ? '분류 제안 확인 중' : '분류 제안 확인'}
                    </button>
                  </div>
                  {suggestionError && (
                    <p role="alert" className="tr-alert">
                      {suggestionError}
                    </p>
                  )}
                  {proposal && (
                    <div role="status" className="tr-proposal">
                      <p className="tr-proposal-head">
                        <strong>{categoryLabels[proposal.category]}</strong>
                        {proposal.category !== 'UNKNOWN' && (
                          <span
                            className={
                              proposal.confidence < 0.85 ? 'tr-proposal-weak' : undefined
                            }
                          >
                            {proposal.source === 'AI_INTERPRETED'
                              ? 'AI 제안'
                              : proposal.source === 'USER_INPUT'
                                ? '사용자 확정'
                                : '규칙 제안'}
                            {' · '}신뢰도 {Math.floor(proposal.confidence * 100)}%
                            {proposal.confidence < 0.85 && ' · 낮은 신뢰도, 확인 필요'}
                          </span>
                        )}
                      </p>
                      <p className="tr-proposal-reason">{proposal.reason}</p>
                      <p className="tr-help">제안 선택 후 변경 버튼을 눌러야 저장됩니다.</p>
                      {proposal.category !== 'UNKNOWN' && (
                        <button
                          type="button"
                          className="tr-btn tr-btn-sm"
                          disabled={saving}
                          onClick={() => {
                            setCategory(proposal.category)
                            setCategoryChanged(true)
                          }}
                        >
                          제안 분류 선택
                        </button>
                      )}
                    </div>
                  )}
                </section>
              )}
            <span className="tr-label">{isOut ? '나가는 돈 분류' : '들어오는 돈 분류'}</span>
            <div className="tr-category-options" role="group" aria-label="분류">
              {shown.map((value) => (
                <button
                  type="button"
                  key={value}
                  disabled={saving}
                  aria-pressed={category === value}
                  onClick={() => {
                    setCategory(value)
                    setCategoryChanged(true)
                  }}
                >
                  <PxIcon name={categoryIcon[value]} />
                  {categoryLabels[value]}
                </button>
              ))}
              {!showAll && (
                <button
                  type="button"
                  className="tr-category-more"
                  disabled={saving}
                  aria-expanded={false}
                  onClick={() => setShowAll(true)}
                >
                  <span aria-hidden="true">＋</span>
                  다른 분류
                </button>
              )}
            </div>
            <label className="tr-check">
              <input
                type="checkbox"
                disabled={saving}
                checked={excluded}
                onChange={(event) => {
                  setExcluded(event.target.checked)
                  setExcludedChanged(true)
                }}
              />{' '}
              분석에서 제외
            </label>
            {excluded && (
              <label>
                제외 사유{' '}
                <select
                  disabled={saving}
                  value={reason}
                  onChange={(event) => {
                    setReason(event.target.value as typeof reason)
                    setExcludedChanged(true)
                  }}
                >
                  <option value="PERSONAL">개인 거래</option>
                  <option value="INTERNAL_TRANSFER">내부 이체</option>
                  <option value="OTHER">기타</option>
                </select>
              </label>
            )}
            {row.status === 'OBSERVED' && row.direction === 'OUT' && (
              <label className="tr-check">
                <input
                  type="checkbox"
                  disabled={saving}
                  checked={oneTime}
                  onChange={(event) => setOneTime(event.target.checked)}
                />{' '}
                일회성 지출로 확정
              </label>
            )}
            {row.status === 'OBSERVED' && row.direction === 'OUT' && (
              <p className="tr-help">
                과거 현금 거래는 그대로 두고 반복 여부에만 반영합니다. 분석 제외나 반복 후보
                제외와는 다릅니다.
              </p>
            )}
            {oneTimeChanged && (
              <p className="tr-help">
                일회성 여부는 같은 거래처 전체 변경과 함께 저장할 수 없습니다.
              </p>
            )}
            <label>
              메모 · 직접 입력{' '}
              <input
                disabled={saving}
                maxLength={200}
                value={memo}
                placeholder="예: 배달 수수료, 세무 기장료"
                onChange={(event) => {
                  setMemo(event.target.value)
                  setMemoChanged(true)
                }}
              />
            </label>
            <div className="tr-scope">
              <div className="tr-scope-head">
                <h3>모두 변경할 대상</h3>
                <button
                  type="button"
                  className="tr-btn tr-btn-sm"
                  disabled={saving || previewing}
                  onClick={() => void previewMerchant()}
                >
                  {previewing ? '대상 확인 중' : '같은 거래처 대상 확인'}
                </button>
              </div>
              {!preview && !scopeError && (
                <p className="tr-help">
                  같은 거래처 거래에 한 번에 적용하려면 먼저 대상을 확인해 주세요. 확인한 시점의
                  대상에만 저장됩니다.
                </p>
              )}
              {scopeError && (
                <p role="alert" className="tr-alert">
                  {scopeError}
                </p>
              )}
              {preview && (
                <>
                  <p className="tr-scope-summary">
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
                </>
              )}
            </div>
            {notice && (
              <p
                role={notice.includes('저장') ? 'status' : 'alert'}
                className={notice.includes('저장') ? 'tr-help' : 'tr-alert'}
              >
                {notice}
              </p>
            )}
          </div>
          <footer className="tr-dialog-actions">
            <button type="button" disabled={saving} onClick={() => void save('THIS_ONLY')}>
              이번 거래만 변경
            </button>
            <button
              type="button"
              className="tr-primary"
              disabled={merchantBlocked}
              title={merchantReason}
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
