import { HistoryScreen } from './HistoryScreen'
import { demoHistory, loadSampleHistory, loadSampleHistoryResult } from './sample'

export { HistoryScreen } from './HistoryScreen'
export { SavePlanDialog } from './SavePlanDialog'
export type { HistoryLoader, HistorySnapshot, SavePlan, SaveTarget, ActivatePlan } from './model'

export function PrototypeHistory({ onNew }: { onNew?: () => void }) {
  return (
    <HistoryScreen
      businessId={demoHistory.businessId}
      storeId={demoHistory.storeId}
      load={loadSampleHistory}
      loadResult={loadSampleHistoryResult}
      onNew={onNew}
    />
  )
}
