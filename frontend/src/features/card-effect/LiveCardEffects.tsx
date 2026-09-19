import { useState, type CSSProperties } from 'react'
import type { EditorCard, EditorEffect } from '@/features/scenario-draft/scenarioEditorApi'
import { PrototypeDialog, PrototypeDialogTitle } from '@/shared/ui/PrototypeDialog'
import { useRecommendation } from '@/features/card-library/useRecommendation'
import { SOURCE_LABELS, type EffectSuggestion } from '@/features/card-library/recommendation'
import './liveCardEffects.css'
import { useCardImpact } from './useCardImpact'
import type { CardImpactEffect } from './impactApi'
import {
  editableEffect,
  effectInputs,
  storedEffects,
  type StoredEffectInput,
} from './storedEffects'

const names: Record<string, string> = {
  REVENUE_RATE_CHANGE: '매출 변화',
  EXPENSE_RATE_CHANGE: '지출 변화',
  ONE_TIME_EXPENSE: '일회성 지출',
  RECURRING_EXPENSE: '반복 지출',
  ONE_TIME_INCOME: '일회성 수입',
  RECURRING_INCOME: '반복 수입',
  SETTLEMENT_DELAY: '입금 지연',
}
const field: CSSProperties = {
  display: 'flex',
  flexDirection: 'column',
  gap: 6,
  font: 'var(--fw-regular) 12px/1.5 var(--font-ui)',
}
const button: CSSProperties = {
  border: '1px solid var(--line)',
  borderRadius: 8,
  padding: '10px 16px',
  background: 'var(--white)',
  color: 'var(--text-title)',
  cursor: 'pointer',
}

/** Saved-card variant of the prototype ripple dialog. All writes use the caller's CARD-03/ETag. */
export function LiveCardEffects({
  card,
  months,
  scope,
  twinVersion,
  busy,
  onSave,
  onClose,
  onReload,
}: {
  card: EditorCard
  months: string[]
  scope: { businessId: string; storeId: string }
  twinVersion: number
  busy: boolean
  onSave: (effects: EditorEffect[]) => Promise<boolean>
  onClose: () => void
  onReload?: () => void
}) {
  const [effects, setEffects] = useState(card.effects)
  const [inputs, setInputs] = useState(() => effectInputs(card.effects))
  const [error, setError] = useState<string | null>(null)
  const edit = (index: number, patch: Partial<StoredEffectInput>) => {
    setInputs((current) =>
      current.map((input, i) => (i === index ? { ...input, confirmed: false, ...patch } : input)),
    )
    setError(null)
  }
  let confirmed: EditorEffect[] = []
  try {
    confirmed = storedEffects({ ...card, effects }, inputs, months)
  } catch {
    /* Incomplete input cannot be summarized. */
  }
  const advice = useRecommendation({
    context: { ...scope, twinVersion },
    presetId: card.presetId,
    title: card.title,
    directEffects: effects
      .filter((effect) => effect.effectRole === 'DIRECT' && effect.enabled)
      .map((effect) => ({
        effectType: effect.effectType,
        direction: effect.direction,
        rateBasis: typeof effect.rateBasis === 'string' ? effect.rateBasis : null,
      })),
  })
  const impact = useCardImpact({
    context: scope,
    card: card.title,
    effects: confirmed
      .filter((effect) => effect.enabled && effect.confirmedByUser)
      .map(
        (effect) =>
          ({
            effectRole: effect.effectRole,
            effectType: effect.effectType,
            enabled: true,
            inputMode: effect.inputMode,
            value: effect.value ?? undefined,
            valueUnit: effect.valueUnit,
            direction: effect.direction,
            valueOperation:
              typeof effect.valueOperation === 'string' ? effect.valueOperation : undefined,
            rateBasis: typeof effect.rateBasis === 'string' ? effect.rateBasis : undefined,
            recurrence: typeof effect.recurrence === 'string' ? effect.recurrence : undefined,
            startOffsetMonths:
              typeof effect.startOffsetMonths === 'number' ? effect.startOffsetMonths : undefined,
            durationMonths:
              typeof effect.durationMonths === 'number' ? effect.durationMonths : undefined,
          }) satisfies CardImpactEffect,
      ),
    months: card.executionMonths,
    scheduleMode: card.scheduleMode === 'AUTO_PLACED' ? 'AUTO_PLACED' : 'USER_SELECTED',
  })
  const add = (suggestion?: EffectSuggestion, manualType = 'REVENUE_RATE_CHANGE') => {
    const type = suggestion?.effectType ?? manualType
    const effect: EditorEffect = {
      effectRole: 'BUTTERFLY',
      effectType: type,
      enabled: true,
      inputMode: 'DIRECT',
      value: null,
      valueUnit: type.endsWith('_RATE_CHANGE')
        ? 'RATE'
        : type === 'SETTLEMENT_DELAY'
          ? 'DAY'
          : 'KRW',
      direction: suggestion?.direction ?? 'INCREASE',
      rateBasis:
        suggestion?.rateBasis ??
        (type === 'EXPENSE_RATE_CHANGE'
          ? 'BASELINE_OPERATING_EXPENSE'
          : type === 'REVENUE_RATE_CHANGE'
            ? 'BASELINE_REVENUE'
            : null),
      periodAnchor: 'FIRST_EXECUTION',
      startOffsetMonths: null,
      durationMonths: null,
      confirmedByUser: false,
      source: suggestion ? 'AI_SUGGESTION' : 'USER_INPUT',
      scope: { type: 'STORE', referenceKey: null },
      valueOperation: 'DELTA',
      recurrence: type.startsWith('RECURRING') ? 'MONTHLY' : 'NONE',
      changeCause: type.includes('EXPENSE') ? 'COST_CHANGE' : 'USER_ESTIMATE',
    }
    setEffects((current) => [...current, effect])
    setInputs((current) => [...current, ...effectInputs([effect])])
  }
  const close = () => {
    if (!busy) onClose()
  }
  const save = async () => {
    try {
      const payload = storedEffects({ ...card, effects }, inputs, months)
      if (await onSave(payload)) onClose()
      else
        setError('저장하지 못했어요. 입력은 유지했어요. 최신 초안을 확인한 뒤 다시 시도해 주세요.')
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : '입력을 확인해 주세요.')
    }
  }
  return (
    <PrototypeDialog
      label={card.title + '을 하면 따라오는 일'}
      onClose={close}
      style={{
        position: 'fixed',
        inset: 0,
        background: 'var(--scrim)',
        zIndex: 300,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: 24,
      }}
    >
      <div
        className="ripple-dialog live-ripple-effects"
        style={{
          width: 'min(720px, 100%)',
          maxHeight: '88vh',
          overflowY: 'auto',
          boxSizing: 'border-box',
          background: 'var(--white)',
          borderRadius: 22,
          padding: '26px 26px 22px',
          boxShadow: '0 20px 56px rgba(23,21,20,.3)',
          display: 'flex',
          flexDirection: 'column',
          gap: 20,
        }}
      >
        <div style={{ display: 'flex', gap: 12, alignItems: 'start' }}>
          <div style={{ flex: 1 }}>
            <span
              style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}
            >
              나비효과
            </span>
            <PrototypeDialogTitle style={{ margin: '8px 0', font: '700 20px/1.35 var(--font-ui)' }}>
              {card.title}을 하면 따라오는 일
            </PrototypeDialogTitle>
            <p style={{ ...field, margin: 0 }}>
              따라오는 매출과 지출을 직접 정해서 시뮬레이션에 적용해보세요.
            </p>
          </div>
          <button style={button} disabled={busy} aria-label="닫기" onClick={close}>
            ×
          </button>
        </div>
        <section style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <strong>이 카드를 하면 따라올 수 있는 일</strong>
          <button
            style={button}
            disabled={busy || advice.unavailable || advice.state.status === 'REQUESTING'}
            onClick={() => void advice.request()}
          >
            AI 추천 확인
          </button>
          {advice.state.basis && (
            <small>
              근거 버전 {advice.state.basis.twinVersion} · {advice.state.basis.dataAsOf}
            </small>
          )}
          {advice.state.status === 'AVAILABLE' &&
            advice.state.suggestions.map((suggestion) => (
              <div key={suggestion.suggestionId}>
                <button
                  style={button}
                  disabled={
                    busy ||
                    suggestion.effectType === 'SETTLEMENT_DELAY' ||
                    suggestion.effectType.endsWith('_EXPENSE')
                  }
                  onClick={() => add(suggestion)}
                >
                  {suggestion.title} 추가
                </button>
                {(suggestion.effectType === 'SETTLEMENT_DELAY' ||
                  suggestion.effectType.endsWith('_EXPENSE')) && (
                  <small>
                    입금 지연·금액형 지출의 결제 설정은 이 편집기에서 아직 지원하지 않아요.
                  </small>
                )}
                <p>{suggestion.reason}</p>
                <small>
                  {suggestion.sourceRefs
                    .map((ref) => SOURCE_LABELS[ref.type] + (ref.label ? ' · ' + ref.label : ''))
                    .join(' · ')}
                </small>
                {suggestion.limitations.map((text, index) => (
                  <p key={index}>{text}</p>
                ))}
              </div>
            ))}
          {(advice.unavailable || advice.state.status.startsWith('UNAVAILABLE')) && (
            <p role="status">추천을 확인할 수 없어요. 효과는 직접 입력할 수 있어요.</p>
          )}
          {advice.state.status === 'STALE' && (
            <p role="status">입력이 달라졌어요. 추천을 다시 확인해 주세요.</p>
          )}
          <button style={button} disabled={busy} onClick={() => add()}>
            매출 효과 직접 추가
          </button>
          <button
            style={button}
            disabled={busy}
            onClick={() => add(undefined, 'EXPENSE_RATE_CHANGE')}
          >
            지출 효과 직접 추가
          </button>
          {advice.state.limitations.map((text, index) => (
            <small key={index}>{text}</small>
          ))}
        </section>
        <div className="ripple-sides" style={{ display: 'flex', gap: 12 }}>
          {[true, false].map((positive) => (
            <div
              key={String(positive)}
              style={{
                flex: 1,
                minWidth: 0,
                display: 'flex',
                flexDirection: 'column',
                gap: 12,
                padding: 14,
                borderRadius: 14,
                background: positive ? '#EDF7F2' : '#FDF0EE',
              }}
            >
              <strong
                style={{
                  color: positive ? 'var(--money-in)' : '#D92D20',
                  font: 'var(--fw-bold) 13px/1.4 var(--font-ui)',
                }}
              >
                {positive ? '좋은 쪽으로 따라오는 일' : '주의할 점'}
              </strong>
              {effects.map(
                (effect, index) =>
                  effect.effectRole === 'BUTTERFLY' &&
                  ((effect.effectType.includes('INCOME') ||
                    effect.effectType === 'REVENUE_RATE_CHANGE') ===
                    (inputs[index]!.direction === 'INCREASE')) ===
                    positive && (
                    <fieldset
                      key={effect.effectId ?? index}
                      disabled={busy}
                      style={{
                        border: '1px solid var(--line)',
                        borderRadius: 10,
                        padding: 16,
                        display: 'flex',
                        flexDirection: 'column',
                        gap: 12,
                      }}
                    >
                      <legend>{names[effect.effectType] ?? effect.effectType}</legend>
                      {!editableEffect(effect) ? (
                        <p>이 효과의 고급 설정은 그대로 보존돼요.</p>
                      ) : (
                        <>
                          <label>
                            <input
                              type="checkbox"
                              checked={inputs[index]!.enabled}
                              onChange={(event) =>
                                edit(index, {
                                  enabled: event.target.checked,
                                  confirmed: inputs[index]!.confirmed,
                                })
                              }
                            />{' '}
                            적용
                          </label>
                          <fieldset
                            disabled={!inputs[index]!.enabled}
                            style={{
                              border: 0,
                              padding: 0,
                              display: 'grid',
                              gridTemplateColumns: 'repeat(2,minmax(0,1fr))',
                              gap: 12,
                            }}
                          >
                            <label style={field}>
                              {names[effect.effectType]} 값 (
                              {effect.valueUnit === 'RATE'
                                ? '%'
                                : effect.valueUnit === 'DAY'
                                  ? '일'
                                  : '원'}
                              )
                              <input
                                inputMode="decimal"
                                value={inputs[index]!.value}
                                onChange={(event) => edit(index, { value: event.target.value })}
                              />
                            </label>
                            <label style={field}>
                              방향
                              <select
                                value={inputs[index]!.direction}
                                onChange={(event) =>
                                  edit(index, {
                                    direction: event.target.value as StoredEffectInput['direction'],
                                  })
                                }
                              >
                                <option value="INCREASE">증가</option>
                                <option value="DECREASE">감소</option>
                              </select>
                            </label>
                            {effect.valueUnit === 'RATE' && (
                              <label style={field}>
                                기준
                                <select
                                  value={inputs[index]!.rateBasis}
                                  onChange={(event) =>
                                    edit(index, { rateBasis: event.target.value })
                                  }
                                >
                                  <option value="">선택</option>
                                  {effect.effectType !== 'EXPENSE_RATE_CHANGE' && (
                                    <option value="BASELINE_REVENUE">기본 예상 매출</option>
                                  )}
                                  {effect.effectType !== 'REVENUE_RATE_CHANGE' && (
                                    <option value="BASELINE_OPERATING_EXPENSE">
                                      기본 예상 운영비
                                    </option>
                                  )}
                                </select>
                              </label>
                            )}
                            <label style={field}>
                              첫 실행 후 시작 (개월)
                              <input
                                inputMode="numeric"
                                value={inputs[index]!.startOffsetMonths}
                                onChange={(event) =>
                                  edit(index, { startOffsetMonths: event.target.value })
                                }
                              />
                            </label>
                            <label style={field}>
                              적용 기간 (개월)
                              <input
                                inputMode="numeric"
                                value={inputs[index]!.durationMonths}
                                onChange={(event) =>
                                  edit(index, { durationMonths: event.target.value })
                                }
                              />
                            </label>
                            <label>
                              <input
                                type="checkbox"
                                checked={inputs[index]!.confirmed}
                                onChange={(event) =>
                                  edit(index, { confirmed: event.target.checked })
                                }
                              />{' '}
                              값·방향·기준·기간 확인
                            </label>
                          </fieldset>
                        </>
                      )}
                    </fieldset>
                  ),
              )}
            </div>
          ))}{' '}
        </div>
        <section
          className="ripple-summary"
          style={{ padding: '14px 16px', borderRadius: 14, background: '#F7F8FA' }}
        >
          <button
            style={button}
            disabled={busy || impact.reason !== 'READY' || impact.state.status === 'REQUESTING'}
            onClick={() => void impact.request()}
          >
            종합 영향 요약
          </button>
          {impact.state.status === 'AVAILABLE' && <p>{impact.state.summary}</p>}
          {impact.state.status === 'STALE' && (
            <p role="status">입력이 달라졌어요. 요약을 다시 요청해 주세요.</p>
          )}
          {impact.state.status === 'UNAVAILABLE' && (
            <p role="status">요약을 받지 못했어요. 직접 입력과 저장은 가능해요.</p>
          )}
          {impact.state.limitations.map((text, index) => (
            <small key={index}>{text}</small>
          ))}
        </section>
        {error && <div role="alert">{error}{onReload && <button style={button} disabled={busy} onClick={onReload}>입력 버리고 최신 초안 확인</button>}</div>}
        <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10 }}>
          <button style={button} disabled={busy} onClick={close}>
            취소
          </button>
          <button
            style={{ ...button, background: 'var(--brand)', color: 'var(--white)' }}
            disabled={busy}
            onClick={() => void save()}
          >
            계획에 적용
          </button>
        </div>
      </div>
    </PrototypeDialog>
  )
}
