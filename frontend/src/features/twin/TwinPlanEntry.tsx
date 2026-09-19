import type { ReactNode } from 'react'
import { useTwin } from './useTwin'
import { SimulationButton, TwinNotice } from './TwinReport'
import styles from './twin.module.css'

export function TwinPlanGate({ children }: { children: ReactNode }) {
  const state = useTwin()
  if (state.simulationReady) return <>{children}</>
  return (
    <div className={styles.report}>
      <h1 className={styles.heading}>시뮬레이션을 준비하고 있어요</h1>
      <TwinNotice state={state} />
      <p className={styles.note}>
        자료 부족 · 비용·정산·지급 일정과 현금 예상이 준비되어야 새 계획을 계산하거나 미리 볼 수
        있어요.
      </p>
      <SimulationButton ready={false} />
    </div>
  )
}
export { ActivePlanDashboard as TwinPlanDashboard } from '@/features/dashboard/ActivePlanDashboard'
