import { useState } from 'react'
import { Waiting } from '@/features/bank-connection/BankAccounts'
import { TwinAnalysis } from './TwinAnalysis'
import { TwinNotice } from './TwinReport'
import { useTwin } from './useTwin'
import styles from './twin.module.css'

/** Entered only after the user requests the next simulation step. */
export function AutomaticSimulationPreparation({ onCancel }: { onCancel: () => void }) {
  const state = useTwin()
  const [completedVersion, setCompletedVersion] = useState<number>()
  const pending = state.calculationReconciling || [
    state.data?.twin.calculation?.status,
    state.data?.baseline.calculation?.status,
  ].some(status => status === 'PENDING' || status === 'RUNNING')

  if (state.error) return <><TwinNotice state={state} /><button onClick={onCancel}>카드 선택으로 돌아가기</button></>
  if (pending && state.delayed) return <section className={styles.section}>
    <p role="status">계산이 지연되고 있어요. 선택한 카드는 그대로 유지돼요.</p>
    <button className={styles.retry} onClick={state.refresh}>계산 상태 다시 확인</button>
    <button className={styles.retry} onClick={onCancel}>카드 선택으로 돌아가기</button>
  </section>
  if (!state.scope || state.loading || pending || state.simulationReady ||
    (completedVersion !== undefined && state.data?.twin.twinVersion !== completedVersion))
    return <Waiting label="시뮬레이션 조건을 자동으로 준비하고 있어요" onLeave={onCancel}
      tips={['선택한 카드와 금액은 그대로 유지돼요.', '준비가 끝나면 다음 단계로 바로 이어져요.']} />

  if (completedVersion === undefined)
    return <TwinAnalysis startFor={state.scope} onConnections={onCancel}
      onDone={version => { setCompletedVersion(version); state.selectVersion(version) }} />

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
