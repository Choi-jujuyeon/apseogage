import { useEffect, useRef, useState } from 'react'
import * as Dialog from '@radix-ui/react-dialog'
import { ApiError } from '@/shared/api/client'
import { transactionReviewApi } from './api'
import type { ClassificationProposal } from './api'
import { categoryLabels, transactionCategories } from './model'
import type { ClassificationScope, Scope, Transaction, UpdateInput } from './model'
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

  return (
    <Dialog.Root open onOpenChange={(open) => !open && !saving && onClose()}>
      <Dialog.Portal>
        <Dialog.Overlay className="tr-overlay" />
        <Dialog.Content
          className="tr-dialog"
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
            <strong>다음 거래처를 어떻게 분류할까요?</strong>
            <div className="tr-merchant">
              <span aria-hidden="true">{row.direction === 'OUT' ? '↗' : '↙'}</span>
              <div>
                <strong>{row.counterparty ?? row.description ?? '거래처 정보 없음'}</strong>
                <small>{row.memo ?? (row.counterparty ? row.description : null) ?? '선택한 거래'}</small>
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
            {row.status === 'OBSERVED' &&
              !row.excluded &&
              ['BANK_TRANSACTION', 'POS_SALE'].includes(row.eventType) && (
                <section className="tr-scope" aria-label="분류 제안">
                  <button disabled={saving || suggesting} onClick={() => void suggest()}>
                    {suggesting ? '분류 제안 확인 중' : '분류 제안 확인'}
                  </button>
                  {suggestionError && <p role="alert">{suggestionError}</p>}
                  {proposal && (
                    <div role="status">
                      <strong>{categoryLabels[proposal.category]}</strong>
                      {proposal.category !== 'UNKNOWN' && (
                        <p>
                          {proposal.source === 'AI_INTERPRETED'
                            ? 'AI 제안'
                            : proposal.source === 'USER_INPUT'
                              ? '사용자 확정'
                              : '규칙 제안'}
                          {' · '}신뢰도 {Math.floor(proposal.confidence * 100)}%
                          {proposal.confidence < 0.85 && ' · 낮은 신뢰도, 확인 필요'}
                        </p>
                      )}
                      <p>{proposal.reason}</p>
                      <p className="tr-help">제안 선택 후 변경 버튼을 눌러야 저장됩니다.</p>
                      {proposal.category !== 'UNKNOWN' && (
                        <button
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
            <span className="tr-help">
              {row.direction === 'OUT' ? '나가는 돈 분류' : '들어오는 돈 분류'}
            </span>
            <div className="tr-category-options" role="group" aria-label="분류">
              {transactionCategories.map((value) => (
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
                  <span aria-hidden="true">{category === value ? '✓' : '○'}</span>
                  {categoryLabels[value]}
                </button>
              ))}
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
              <button disabled={saving || previewing} onClick={() => void previewMerchant()}>
                {previewing ? '대상 확인 중' : '같은 거래처 대상 확인'}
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
              disabled={
                saving || previewing || oneTimeChanged || preview?.appliedScope !== 'SAME_MERCHANT'
              }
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
