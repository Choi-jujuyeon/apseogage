import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Waiting } from '@/features/bank-connection/BankAccounts'
import { TwinNotice } from './TwinReport'
import { useTwin } from './useTwin'
import { twinApi } from './api'
import styles from './twin.module.css'

/** Reuse saved analysis; simulation entry must never create a transaction-analysis job. */
export function AutomaticSimulationPreparation({ onCancel }: { onCancel: () => void }) {
  const state = useTwin()
  const [latestVersion, setLatestVersion] = useState<number>()
  const [latestError, setLatestError] = useState(false)
  const [checkAttempt, setCheckAttempt] = useState(0)
  const stateRef = useRef(state)
  useLayoutEffect(() => { stateRef.current = state })
  const scope = state.scope
  useEffect(() => {
    if (!scope) return
    const controller = new AbortController()
    setLatestVersion(undefined)
    setLatestError(false)
    void twinApi.current(scope, controller.signal).then(twin => {
      if (controller.signal.aborted) return
      setLatestVersion(twin.twinVersion)
      if (twin.twinVersion !== stateRef.current.data?.twin.twinVersion)
        stateRef.current.selectVersion(twin.twinVersion!)
    }).catch(() => { if (!controller.signal.aborted) setLatestError(true) })
    return () => controller.abort()
    // One fresh read per store/explicit retry, not per useTwin render.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [scope?.userId, scope?.businessId, scope?.storeId, checkAttempt])
  const pending = state.calculationReconciling || [
    state.data?.twin.calculation?.status,
    state.data?.baseline.calculation?.status,
  ].some(status => status === 'PENDING' || status === 'RUNNING')

  if (state.error) return <><TwinNotice state={state} /><button onClick={onCancel}>카드 선택으로 돌아가기</button></>
  if (latestError) return <section className={styles.section}>
    <p role="alert">최신 분석을 확인하지 못했어요. 다시 확인해 주세요.</p>
    <button className={styles.retry} onClick={() => setCheckAttempt(n => n + 1)}>최신 분석 다시 확인</button>
    <button className={styles.retry} onClick={onCancel}>카드 선택으로 돌아가기</button>
  </section>
  if (pending && state.delayed) return <section className={styles.section}>
    <p role="status">계산이 지연되고 있어요. 선택한 카드는 그대로 유지돼요.</p>
    <button className={styles.retry} onClick={state.refresh}>계산 상태 다시 확인</button>
    <button className={styles.retry} onClick={onCancel}>카드 선택으로 돌아가기</button>
  </section>
  if (!state.scope || state.loading || state.query?.isFetching || pending || state.simulationReady ||
    latestVersion === undefined ||
    state.data?.twin.twinVersion !== latestVersion)
    return <Waiting label="저장된 분석 결과를 확인하고 있어요" onLeave={onCancel}
      tips={['선택한 카드와 금액은 그대로 유지돼요.', '준비가 끝나면 다음 단계로 바로 이어져요.']} />

  return <section className={styles.section}>
    <p role="alert">현재 자료로 시뮬레이션 조건을 준비하지 못했어요. 자료 연결과 분석 상태를 확인해 주세요.</p>
    <TwinNotice state={state} />
    {state.data?.baseline.calculation?.retryable &&
      <button className={styles.button} disabled={state.retrying} onClick={() => void state.retryCalculation()}>계산 다시 시도</button>}
    <button className={styles.retry} onClick={state.refresh}>분석 상태 다시 확인</button>
    <button className={styles.retry} onClick={onCancel}>카드 선택으로 돌아가기</button>
    {state.retryError && <p role="alert">{state.retryError}</p>}
  </section>
}
