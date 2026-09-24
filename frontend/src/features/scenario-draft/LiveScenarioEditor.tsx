import { PlanDialog } from '@/features/simulation-history/PlanDialog'
import { useRecommendations } from './useRecommendations'
import { storedEffectBands } from '@/features/card-effect/storedEffects'
import { LiveCardEffects } from '@/features/card-effect/LiveCardEffects'
import { SimulationExecution } from '@/features/job-status/SimulationExecution'
import { createSimulationBinding } from './simulationBinding'
import { checkedEditorPreview } from './editorPreview'
import { placementChanges, type PlacementLayout } from './livePlacementInput'
import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { parseManWonInput } from '@/shared/lib/money'
import { twinApi } from '@/features/twin/api'
import { baselineRevenueManWon, readRippleBasis } from '@/features/card-effect'
import type { Baseline } from '@/features/twin/model'
import { TwinPlanGate } from '@/features/twin/TwinPlanEntry'
import { AutomaticSimulationPreparation } from '@/features/twin/AutomaticSimulationPreparation'
import { useQuery } from '@tanstack/react-query'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'
import type { PublicCardPreset } from '@/features/card-library/publicCatalog'
import { createCard10Classifier } from '@/features/card-library'
import type { TwinScope } from '@/features/twin/model'
import { useLiveScenario } from './useLiveScenario'
import type { customCardInput } from './customCardInput'
import type { EditorCard } from './scenarioEditorApi'
import { scenarioEditorApi, type EditorScenario } from './scenarioEditorApi'
import {
  cardCreateInput,
  timelineInput,
  operatingPolicyInput,
  type DatedPlans,
} from './editorInput'

interface Props {
  view: string
  onGo: (view: string) => void
  scope: TwinScope
  twinVersion?: number
  simulationReady?: boolean
  months: string[]
  /**
   * 현재 Twin의 기본 예상. 초안이 다른 Twin을 참조하면 동결 기준을 별도로 조회한다.
   * (`S15P21A308-459` · `FR-TWIN-008`).
   */
  baseline?: Baseline | null
}
export function LiveScenarioEditor(props: Props) {
  return <ScopedEditor key={JSON.stringify(props.scope)} {...props} />
}
function ScopedEditor({
  view,
  onGo,
  scope,
  twinVersion,
  months: currentMonths,
  baseline,
  simulationReady = true,
}: Props) {
  const state = useLiveScenario(scope, twinVersion, true)
  const doc = state.draft
  // 단계를 옮기면 이전 단계의 저장 실패 문구를 내린다. 이 컴포넌트는 scope 가 같으면
  // 리마운트되지 않아, 내리지 않으면 한 번의 실패가 모든 단계에 남는다.
  const dismiss = state.dismiss
  useEffect(() => {
    dismiss()
  }, [view, dismiss])
  const frozen = useQuery({
    queryKey: [
      'scenario-baseline',
      scope.userId,
      scope.businessId,
      scope.storeId,
      doc?.twinVersion,
    ],
    enabled: !!doc && doc.twinVersion !== twinVersion,
    retry: false,
    queryFn: ({ signal }) => twinApi.baseline(scope, doc!.twinVersion, signal),
  })
  const months =
    doc && doc.twinVersion !== twinVersion
      ? frozen.isError
        ? []
        : (frozen.data?.monthly?.map((row) => row.month!) ?? [])
      : currentMonths
  const selectedBaseline =
    doc?.twinVersion === twinVersion ? baseline : frozen.isError ? null : frozen.data
  const matchedBaseline =
    selectedBaseline?.twinVersion === doc?.twinVersion ? selectedBaseline : null
  const revenue = baselineRevenueManWon(readRippleBasis(matchedBaseline))
  const [input, setInput] = useState<{ picked: string[]; amounts: Record<string, number> } | null>(
    null,
  )
  const [scheduleInput, setScheduleInput] = useState<{
    version: number
    plans: DatedPlans
    autos: Record<string, boolean>
    allowed: Record<string, number[]>
  } | null>(null)
  const [policyInput, setPolicyInput] = useState<{
    version: number
    type: string
    percent: number
  } | null>(null)
  const [effectEditor, setEffectEditor] = useState<{
    card: EditorScenario['cards'][number]
    etag: string
    scenarioId: string
    twinVersion: number
  } | null>(null)
  const [inputError, setInputError] = useState<string | null>(null)
  const [preparing, setPreparing] = useState(false)
  const continuePreparation = useRef(() => {})
  const pendingAction = useRef<
    | { kind: 'cards'; selection: string[]; values: Record<string, number>; presets: PublicCardPreset[] }
    | { kind: 'custom'; body: ReturnType<typeof customCardInput>; key: string; resolve: (card: EditorCard | null) => void }
    | null
  >(null)
  const cancelPreparation = () => {
    if (pendingAction.current?.kind === 'custom') pendingAction.current.resolve(null)
    pendingAction.current = null
    setPreparing(false)
  }
  useEffect(() => () => {
    if (pendingAction.current?.kind === 'custom') pendingAction.current.resolve(null)
    pendingAction.current = null
  }, [])
  const addKeys = useRef(new Map<string, string>())
  const activeCards = doc?.cards.filter((c) => c.status !== 'INACTIVE') ?? []
  const picked = input?.picked ?? activeCards.map((c) => c.cardId)
  const amounts =
    input?.amounts ??
    Object.fromEntries(
      activeCards.flatMap((c) => {
        const effect = c.effects.find((e) => e.effectRole === 'DIRECT' && e.valueUnit === 'KRW')
        return effect?.value != null
          ? [
              [
                c.cardId,
                (((
                  effect.effectType.endsWith('_EXPENSE')
                    ? effect.direction === 'INCREASE'
                    : effect.direction === 'DECREASE'
                )
                  ? -1
                  : 1) *
                  effect.value) /
                  10000,
              ],
            ]
          : []
      }),
    )
  const storedPlans = Object.fromEntries(
    activeCards.map((c) => [
      c.cardId,
      {
        starts: c.executionMonths.map((m) => months.indexOf(m)).filter((i) => i >= 0),
        len: c.runDurationMonths ?? 1,
      },
    ]),
  )
  const plans =
    doc && scheduleInput?.version === doc.scenarioVersion ? scheduleInput!.plans : storedPlans
  const labels = Object.fromEntries(activeCards.map((c) => [c.cardId, c.title]))
  const start = async () => {
    if (simulationReady && (await state.begin())) onGo('sim-pick')
  }
  const createCustom = async (body: ReturnType<typeof customCardInput>, key: string) => {
    if (!simulationReady) {
      setPreparing(true)
      return new Promise<EditorCard | null>(resolve => {
        pendingAction.current = { kind: 'custom', body, key, resolve }
      })
    }
    let created: EditorCard | null = null
    const ok = await state.save(async (initial, signal) => {
      const response = await scenarioEditorApi.addCard(
        scope,
        initial.scenarioId,
        initial.etag,
        body,
        key,
        signal,
      )
      const cardId = (response.data as { cardId?: string })?.cardId
      if (!cardId) throw Error('저장된 카드 식별자를 확인하지 못했어요.')
      const latest = await scenarioEditorApi.detail(scope, initial.scenarioId, signal)
      created = latest.cards.find((card) => card.cardId === cardId) ?? null
      if (!created) throw Error('저장된 카드를 확인하지 못했어요.')
    }, true)
    return ok ? created : null
  }
  const saveCards = async (
    selection: string[],
    values: Record<string, number>,
    presets: PublicCardPreset[],
  ) => {
    setInputError(null)
    setInput({ picked: selection, amounts: values })
    if (!simulationReady) {
      pendingAction.current = { kind: 'cards', selection, values, presets }
      setPreparing(true)
      return
    }
    try {
      const ok = await state.save(async (initial, signal) => {
        const commands = selection.map((id) => {
          const existing = initial.cards.find((c) => c.presetId === id || c.cardId === id)
          const preset = presets.find((p) => p.presetId === id)
          if (existing) return { existing, value: values[id] }
          if (!preset) throw Error('카드 기준을 확인해 주세요.')
          return { body: cardCreateInput(preset, values[id]) }
        })
        let latest = initial
        for (const command of commands) {
          if ('body' in command) {
            const fingerprint = JSON.stringify(command.body)
            let key = addKeys.current.get(fingerprint)
            if (!key) {
              key = crypto.randomUUID()
              addKeys.current.set(fingerprint, key)
            }
            await scenarioEditorApi.addCard(
              scope,
              latest.scenarioId,
              latest.etag,
              command.body,
              key,
              signal,
            )
          } else if (command.existing) {
            const parsed = parseManWonInput(
              command.value == null ? '' : String(Math.abs(command.value)),
            )
            if (parsed.status !== 'OK') throw Error('금액을 확인해 주세요.')
            const value = parsed.won
            await scenarioEditorApi.patchCard(
              scope,
              latest.scenarioId,
              command.existing.cardId,
              latest.etag,
              {
                status: 'READY',
                effects: command.existing.effects.map((effect) =>
                  effect.effectRole === 'DIRECT' && effect.valueUnit === 'KRW'
                    ? { ...effect, value, confirmedByUser: true }
                    : effect,
                ),
              },
              signal,
            )
          }
          latest = await scenarioEditorApi.detail(scope, latest.scenarioId, signal)
        }
        for (const card of latest.cards.filter(
          (c) =>
            c.status !== 'INACTIVE' &&
            !selection.includes(c.cardId) &&
            !selection.includes(c.presetId ?? c.cardId),
        )) {
          await scenarioEditorApi.patchCard(
            scope,
            latest.scenarioId,
            card.cardId,
            latest.etag,
            { status: 'INACTIVE' },
            signal,
          )
          latest = await scenarioEditorApi.detail(scope, latest.scenarioId, signal)
        }
      }, true)
      if (ok) {
        setInput(null)
        onGo('sim-when')
      }
    } catch (error) {
      setInputError(error instanceof Error ? error.message : '입력값을 확인해 주세요.')
    }
  }
  const saveMonths = async (
    nextPlans: DatedPlans,
    autos: Record<string, boolean>,
    allowed: Record<string, number[]>,
  ) => {
    if (!doc) return
    setInputError(null)
    try {
      timelineInput(doc, months, nextPlans, autos, allowed)
      const ok = await state.save(async (initial, signal) => {
        let latest = initial
        // Confirm each direct effect's duration together with the explicit schedule choice.
        for (const card of activeCards) {
          const plan = nextPlans[card.cardId]
          if (!plan) continue
          await scenarioEditorApi.patchCard(
            scope,
            latest.scenarioId,
            card.cardId,
            latest.etag,
            {
              effects: card.effects.map((effect) =>
                effect.effectRole === 'DIRECT'
                  ? { ...effect, durationMonths: plan.len, confirmedByUser: true }
                  : effect,
              ),
            },
            signal,
          )
          latest = await scenarioEditorApi.detail(scope, latest.scenarioId, signal)
        }
        return scenarioEditorApi.timeline(
          scope,
          latest.scenarioId,
          timelineInput(latest, months, nextPlans, autos, allowed),
          signal,
        )
      })
      if (ok) onGo('sim-type')
    } catch (error) {
      setInputError(error instanceof Error ? error.message : '시작 연월을 확인해 주세요.')
    }
  }
  const savePolicy = async (type: string, percent: number) => {
    if (!doc) return
    const policy = operatingPolicyInput(doc.operatingPolicy, type, percent)
    if (
      await state.save((current, signal) =>
        scenarioEditorApi.timeline(
          scope,
          current.scenarioId,
          { expectedScenarioVersion: current.scenarioVersion, operatingPolicy: policy, moves: [] },
          signal,
        ),
      )
    )
      onGo('sim-place')
  }
  const Button = prototypeWindow.DS.Button
  // Resume using the newly loaded Twin/draft, not the version captured before preparation.
  useLayoutEffect(() => {
    continuePreparation.current = () => {
      const action = pendingAction.current
      if (!action) return
      pendingAction.current = null
      setPreparing(false)
      if (action.kind === 'cards') void saveCards(action.selection, action.values, action.presets)
      else void createCustom(action.body, action.key).then(action.resolve)
    }
  })
  useEffect(() => {
    if (simulationReady && preparing) continuePreparation.current()
  }, [simulationReady, preparing])
  let content
  if (view === 'sim-intro')
    content = <prototypeWindow.SimIntro onNext={() => onGo('sim-pick')} onSkip={() => onGo('sim-pick')} />
  else if (view === 'sim-pick' && !state.loading)
    content = (
      <>
      <div style={{ display: preparing ? 'none' : undefined }}>
      <prototypeWindow.SimPick
        persistenceEnabled
        onCreateCustom={createCustom}
        existingCards={doc?.cards ?? []}
        saving={state.busy || state.loading || preparing}
        recommendationContext={doc ? { businessId: scope.businessId, storeId: scope.storeId, twinVersion: doc.twinVersion } : null}
        classifier={twinVersion ? createCard10Classifier({ businessId: scope.businessId, storeId: scope.storeId, twinVersion: doc?.twinVersion ?? twinVersion }) : undefined}
        picked={picked}
        amounts={amounts}
        onDraftChange={(p: string[], a: Record<string, number>) => setInput({ picked: p, amounts: a })}
        onNext={saveCards}
        onBack={() => onGo('sim-intro')}
      />
      </div>
      {preparing && !simulationReady && <AutomaticSimulationPreparation onCancel={cancelPreparation} />}
      </>
    )
  else if (state.loading) content = <p role="status">저장된 초안을 불러오는 중이에요.</p>
  else if (!simulationReady && (!doc || preparing))
    content = <TwinPlanGate>{null}</TwinPlanGate>
  else if (!doc)
    content = (
        <div>
          <p>선택한 가게에 편집 중인 계획이 없어요.</p>
          <Button onClick={start} disabled={state.busy || !!state.error}>
            계획 시작
          </Button>
        </div>
      )
  else if (view === 'sim-when' && !months.length)
    content = (
      <p role={frozen.isError ? 'alert' : 'status'}>
        초안이 기준으로 삼은 예상 기간을 확인하고 있어요.
        {frozen.isError && (
          <Button variant="secondary" size="sm" onClick={() => void frozen.refetch()}>
            다시 시도
          </Button>
        )}
      </p>
    )
  else if (view === 'sim-when')
    content = (
      <prototypeWindow.SimWhen
        key={`${doc.scenarioId}:when`}
        saving={state.busy}
        picked={activeCards.map((c) => c.cardId)}
        plans={plans}
        autos={
          scheduleInput?.version === doc.scenarioVersion
            ? scheduleInput.autos
            : Object.fromEntries(
                activeCards.map((c) => [c.cardId, c.scheduleMode === 'AUTO_PLACED']),
              )
        }
        allowedMonths={
          scheduleInput?.version === doc.scenarioVersion
            ? scheduleInput.allowed
            : Object.fromEntries(
                activeCards.map((c) => [
                  c.cardId,
                  c.allowedMonths.map((m) => months.indexOf(m)).filter((i) => i >= 0),
                ]),
              )
        }
        onDraftChange={(
          _sp: unknown,
          auto: Record<string, boolean>,
          pl: DatedPlans,
          allowed: Record<string, number[]>,
        ) => setScheduleInput({ version: doc.scenarioVersion, plans: pl, autos: auto, allowed })}
        liveMonths={months}
        cardLabels={labels}
        onNext={(
          _sp: unknown,
          auto: Record<string, boolean>,
          pl: DatedPlans,
          allowed: Record<string, number[]>,
        ) => saveMonths(pl, auto, allowed)}
        onBack={() => onGo('sim-pick')}
      />
    )
  else if (view === 'sim-type')
    content = (
      <prototypeWindow.SimType
        live
        liveMonths={months}
        liveRevenue={revenue ?? null}
        liveReserve={
          matchedBaseline?.minimumReserveAmount == null
            ? null
            : matchedBaseline.minimumReserveAmount / 10000
        }
        saving={state.busy}
        value={
          policyInput?.version === doc.scenarioVersion
            ? policyInput.type
            : doc.operatingPolicy?.profileType === 'MAX_REVENUE'
              ? 'MAX_REVENUE'
              : 'KEEP_RESERVE'
        }
        onDraftChange={(type: string, percent: number) =>
          setPolicyInput({ version: doc.scenarioVersion, type, percent })
        }
        pct={
          policyInput?.version === doc.scenarioVersion
            ? policyInput.percent
            : doc.operatingPolicy?.reserveRatio == null
              ? 30
              : doc.operatingPolicy.reserveRatio * 100
        }
        onNext={savePolicy}
        onBack={() => onGo('sim-when')}
      />
    )
  else
    content = (
      <LivePlacement
        onEditEffects={(id) => {
          const card = doc.cards.find((card) => card.cardId === id)
          if (card)
            setEffectEditor({
              card,
              etag: doc.etag,
              scenarioId: doc.scenarioId,
              twinVersion: doc.twinVersion,
            })
        }}
        simulationReady={simulationReady}
        scope={scope}
        draft={doc}
        fallbackMonths={months}
        amounts={amounts}
        state={state}
        onSchedule={() => onGo('sim-when')}
        onBack={() => onGo('sim-type')}
      />
    )
  return (
    <div
      className="live-scenario-editor"
      style={{
        display: 'flex',
        flexDirection: 'column',
        flex: 1,
        minWidth: 0,
        width: '100%',
        gap: 16,
      }}
    >
      {doc && (
        <div
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            flexWrap: 'wrap',
            gap: 8,
            font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)',
            color: 'var(--text-muted)',
          }}
        >
          <span>{doc.name} · 저장된 초안</span>
        </div>
      )}
      {content}
      {effectEditor && (
        <LiveCardEffects
          key={effectEditor.card.cardId}
          card={effectEditor.card}
          months={months}
          scope={scope}
          twinVersion={effectEditor.twinVersion}
          busy={state.busy}
          onClose={() => setEffectEditor(null)}
          onReload={() => {
            setEffectEditor(null)
            void state.retry()
          }}
          onSave={(effects) =>
            state.save((_latest, signal) =>
              scenarioEditorApi.patchCard(
                scope,
                effectEditor.scenarioId,
                effectEditor.card.cardId,
                effectEditor.etag,
                { effects },
                signal,
              ),
            )
          }
        />
      )}{' '}
      {(state.error || inputError) && (
        <div
          role="alert"
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 12,
            flexWrap: 'wrap',
            padding: 16,
            border: '1px solid var(--line)',
            borderRadius: 'var(--radius-md)',
            background: 'var(--white)',
            font: 'var(--fw-medium) var(--fs-sm)/1.6 var(--font-ui)',
          }}
        >
          {inputError || state.error}
          <Button
            variant="secondary"
            size="sm"
            onClick={() => {
              setInputError(null)
              void state.retry()
            }}
          >
            저장된 초안 다시 확인
          </Button>
        </div>
      )}
    </div>
  )
}
function LivePlacement({
  state,
  onSchedule,
  scope,
  draft,
  onEditEffects,
  onBack,
  simulationReady,
  fallbackMonths,
  amounts,
}: {
  state: ReturnType<typeof useLiveScenario>
  onSchedule: () => void
  scope: TwinScope
  simulationReady: boolean
  fallbackMonths: string[]
  amounts: Record<string, number>
  onEditEffects: (cardId: string) => void
  draft: EditorScenario
  onBack: () => void
}) {
  const Button = prototypeWindow.DS.Button
  const [pendingPlacement, setPendingPlacement] = useState<{
    layout: PlacementLayout
    cardIds: string[]
  } | null>(null)
  const [placementError, setPlacementError] = useState<string | null>(null)
  const query = useQuery({
    enabled: simulationReady,
    queryKey: [
      'scenario-preview',
      scope.userId,
      scope.businessId,
      scope.storeId,
      draft.scenarioId,
      draft.scenarioVersion,
    ],
    retry: false,
    queryFn: async ({ signal }) =>
      checkedEditorPreview(
        await scenarioEditorApi.preview(
          scope,
          draft.scenarioId,
          {
            inputVersion: draft.scenarioVersion,
            scenarioVersion: draft.scenarioVersion,
            twinVersion: draft.twinVersion,
          },
          signal,
        ),
        draft.scenarioVersion,
        draft.twinVersion,
      ),
  })
  const recommendations = useRecommendations(scope, draft)
  const binding = createSimulationBinding(scope, draft)
  return (
    <SimulationExecution
      binding={binding}
      fullScreen
      onBack={onBack}
      onOpenResult={(id) => {
        window.location.href = '/scenarios/result?resultId=' + encodeURIComponent(id)
      }}
    >
      {({ start, blocked, panel, result }) => {
        const preview = simulationReady && !query.isError ? query.data : undefined
        const cards = draft.cards.filter((card) => card.status !== 'INACTIVE')
        const months = preview?.monthly.map((row) => row.month) ?? fallbackMonths
        const scheduleReady = cards.every(
          (card) =>
            card.runDurationMonths != null &&
            card.runDurationMonths > 0 &&
            card.executionMonths.length > 0 &&
            card.executionMonths.every((month) => months.includes(month)),
        )
        const status = (
          <>
            <div role={query.isError ? 'alert' : 'status'}>
              {!simulationReady
                ? '자료 준비가 끝나면 이 초안을 미리 보거나 계산할 수 있어요.'
                : query.isPending
                  ? '지금 계획을 계산하는 중이에요.'
                  : query.isError
                    ? '미리보기를 계산하지 못했어요.'
                    : !scheduleReady
                      ? '카드의 시작 달과 기간을 이전 단계에서 확인해 주세요.'
                      : '저장된 계획의 미리보기예요.'}
              {query.isError && (
                <Button variant="secondary" size="sm" onClick={() => void query.refetch()}>
                  다시 시도
                </Button>
              )}
            </div>
            {panel}
            {result}
            {recommendations.busy && (
              <div role="status">
                {recommendations.message}
                {recommendations.cancel && (
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => void recommendations.cancel?.()}
                  >
                    추천 계산 취소
                  </Button>
                )}
              </div>
            )}
            {recommendations.error && <p role="alert">{recommendations.error}</p>}
            {recommendations.result && (
              <PlanDialog
                open
                busy={state.busy}
                onClose={recommendations.close}
                title="추천 배치 확인"
                description="확인 후 반영하기를 눌러야 현재 계획이 바뀌어요."
              >
                <p>
                  {recommendations.result.resultState === 'INFEASIBLE'
                    ? '현금 부족 없이 실행할 수 있는 배치를 찾지 못했어요. 카드 금액·허용 월·고정 조건을 확인해 주세요.'
                    : recommendations.result.resultState === 'OPTIMAL'
                      ? '허용 범위 전체를 확인한 추천이에요.'
                      : recommendations.result.resultState === 'BEST_IN_REDUCED'
                        ? '탐색 범위를 줄여 찾은 안이에요. 전체 최적을 보장하지 않아요.'
                        : '제한 시간까지 확인한 안이에요. 살펴보지 못한 배치가 있어요.'}
                </p>
                {recommendations.result.conflicts?.map((conflict, i) => (
                  <p key={i}>{conflict.reason}</p>
                ))}
                {recommendations.chosen && (
                  <>
                    <strong>{recommendations.chosen.title ?? '선택한 유형의 추천'}</strong>
                    <p>{recommendations.chosen.selectionReason}</p>
                    {recommendations.chosen.duplicateAcrossProfiles && (
                      <p>두 유형이 같은 배치를 추천했어요.</p>
                    )}
                    {recommendations.chosen.tradeOff && <p>{recommendations.chosen.tradeOff}</p>}
                    <ul>
                      {recommendations.chosen.approval?.moves.map((move) => (
                        <li key={move.cardId}>
                          {draft.cards.find((c) => c.cardId === move.cardId)?.title ?? move.cardId}:{' '}
                          {move.executionMonths.join(', ')} · 회차당 {move.runDurationMonths}개월
                        </li>
                      ))}
                    </ul>
                    {recommendations.chosen.actions?.map((text, i) => (
                      <p key={i}>{text}</p>
                    ))}
                  </>
                )}
                {recommendations.result.feasible && !recommendations.chosen?.approval && (
                  <p>
                    이 결과에는 선택한 유형의 승인 정보가 없어요. 현재 초안에서 다시 추천을 확인해
                    주세요.
                  </p>
                )}
                {state.error && <p role="alert">{state.error}</p>}
                <Button variant="secondary" disabled={state.busy} onClick={recommendations.close}>
                  현재 배치 유지
                </Button>
                {recommendations.result.feasible && recommendations.chosen?.approval && (
                  <Button
                    disabled={state.busy || !!state.error}
                    onClick={async () => {
                      const approval = recommendations.chosen!.approval!
                      const ok = await state.save((current, signal) => {
                        if (
                          current.scenarioVersion !== approval.source.scenarioVersion ||
                          current.twinVersion !== approval.source.twinVersion
                        )
                          throw Error('추천 기준이 바뀌었어요.')
                        return scenarioEditorApi.timeline(
                          scope,
                          current.scenarioId,
                          { ...approval, expectedScenarioVersion: approval.source.scenarioVersion },
                          signal,
                        )
                      })
                      if (ok) {
                        recommendations.close()
                        setPendingPlacement(null)
                      }
                    }}
                  >
                    이 추천 반영하기
                  </Button>
                )}
              </PlanDialog>
            )}
          </>
        )
        const plans = Object.fromEntries(
          cards.map((card) => [
            card.cardId,
            {
              starts: card.executionMonths
                .map((month) => months.indexOf(month))
                .filter((index) => index >= 0),
              len: card.runDurationMonths ?? 1,
            },
          ]),
        )
        const spans = Object.fromEntries(
          cards
            .filter(
              (card) =>
                plans[card.cardId]!.starts.length > 0 &&
                card.runDurationMonths != null &&
                card.runDurationMonths > 0,
            )
            .map((card) => [
              card.cardId,
              [
                plans[card.cardId]!.starts[0]!,
                plans[card.cardId]!.starts[0]! + card.runDurationMonths! - 1,
              ],
            ]),
        )
        return (
          <prototypeWindow.SimPlace
            key={draft.scenarioId + ':' + draft.scenarioVersion + ':' + months.join(',')}
            picked={cards.map((card) => card.cardId)}
            plans={plans}
            spans={spans}
            live={{
              previewReady: !!preview,
              scheduleReady,
              months,
              amounts,
              busy: state.busy || query.isFetching || recommendations.busy,
              onRecommend: recommendations.request,
              error: state.error,
              onSchedule,
              editedLayout: pendingPlacement
                ? {
                    span: {
                      ...spans,
                      ...Object.fromEntries(
                        pendingPlacement.cardIds
                          .filter((id) => spans[id])
                          .map((id) => [id, pendingPlacement.layout.span[id]]),
                      ),
                    },
                    locks: {
                      ...Object.fromEntries(cards.map((card) => [card.cardId, card.locked])),
                      ...Object.fromEntries(
                        pendingPlacement.cardIds
                          .filter((id) => spans[id])
                          .map((id) => [id, pendingPlacement.layout.locks[id]]),
                      ),
                    },
                  }
                : null,
              onSave: async (layout: PlacementLayout) => {
                setPlacementError(null)
                try {
                  const commands = placementChanges(draft, months, layout)
                  setPendingPlacement({
                    layout,
                    cardIds: commands.map((command) => command.cardId),
                  })
                  const saved = await state.save(async (initial, signal) => {
                    let latest = initial
                    for (const command of commands) {
                      await scenarioEditorApi.patchCard(
                        scope,
                        latest.scenarioId,
                        command.cardId,
                        latest.etag,
                        command.body,
                        signal,
                      )
                      latest = await scenarioEditorApi.detail(scope, latest.scenarioId, signal)
                    }
                  })
                  if (saved) setPendingPlacement(null)
                  else
                    setPlacementError(
                      '일부 카드가 먼저 저장됐을 수 있어요. 초안을 다시 확인해도 나머지 배치 입력은 유지돼요.',
                    )
                } catch (error) {
                  setPlacementError(
                    error instanceof Error ? error.message : '배치를 확인해 주세요.',
                  )
                }
              },
              monthly: preview?.monthly ?? [],
              goals: preview?.goalEvaluation?.monthly,
              labels: Object.fromEntries(cards.map((card) => [card.cardId, card.title])),
              onEditEffects,
              effectBands: Object.fromEntries(
                cards.map((card) => [card.cardId, storedEffectBands(card, months)]),
              ),
              locks: Object.fromEntries(cards.map((card) => [card.cardId, card.locked])),
            }}
            type={
              draft.operatingPolicy?.profileType === 'MAX_REVENUE' ? 'MAX_REVENUE' : 'KEEP_RESERVE'
            }
            pct={(draft.operatingPolicy?.reserveRatio ?? 0) * 100}
            draftName={draft.name}
            onBack={onBack}
            onNext={start}
            executionStatus={
              <>
                {status}
                {placementError && <p role="alert">{placementError}</p>}
              </>
            }
            executionBlocked={
              blocked ||
              !preview ||
              !scheduleReady ||
              state.busy ||
              recommendations.busy ||
              !!state.error ||
              query.isFetching ||
              !simulationReady ||
              cards.some((card) => card.status !== 'READY')
            }
          />
        )
      }}
    </SimulationExecution>
  )
}
