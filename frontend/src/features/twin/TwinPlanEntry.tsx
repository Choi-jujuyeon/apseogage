import type { ReactNode } from 'react'
import { useTwin } from './useTwin'
import { SimulationButton, TwinNotice, TwinSection } from './TwinReport'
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
export function TwinPlanDashboard({ onCreate }: { onCreate?: () => void }) {
  const state = useTwin()
  return (
    <div className={styles.report}>
      <div
        className="prototype-dashboard-columns"
        style={{ display: 'flex', alignItems: 'flex-start', gap: 64 }}
      >
        <div className={styles.section} style={{ flex: 1 }}>
          <p className={styles.note}>현재 적용 계획</p>
          <h1 className={styles.heading}>현재 적용 계획의 결과를 확인할 수 없어요.</h1>
          <p className={styles.note}>가게의 기본 예상은 현재 적용 계획의 계산 결과와 달라요.</p>
          <TwinNotice state={state} />
          <div style={{ display: 'flex', gap: 8, justifyContent: 'flex-end' }}>
            <button
              className={styles.button}
              disabled
              title="현재 적용 계획과 편집할 초안을 확인해야 해요."
            >
              계획 수정하기
            </button>
            <SimulationButton
              ready={state.simulationReady}
              onClick={onCreate}
              label="다른 계획 만들기"
            />
          </div>
          <TwinSection title="월별 순현금흐름">
            <div className={styles.emptyChart}>현재 적용 계획 결과 미제공</div>
          </TwinSection>
        </div>
        <aside className="prototype-dashboard-schedule" style={{ width: 336 }}>
          <h2 className={styles.title}>맞춤 계획 일정</h2>
          <p className={styles.note}>현재 적용 계획의 실행 일정을 확인할 수 없어요.</p>
        </aside>
      </div>
    </div>
  )
}
