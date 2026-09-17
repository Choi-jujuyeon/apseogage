import { ResultReportContent } from './ResultReport'
import { demoAnalysisComparison } from './analysis-sample'
import { useState } from 'react'
import { SavePlanDialog } from '../simulation-history/SavePlanDialog'
import { PublicResultReport } from './PublicResultReport'

export { ResultReport } from './ResultReport'
export type { ComparisonLoader, ComparisonSnapshot } from './model'

/** Explicit preview until the result ID/Job/HTTP adapter is connected; draft cards are not results. */
export function PrototypeResultReport({
  onEdit,
  hideTopEdit,
}: {
  onEdit?: () => void
  hideTopEdit?: boolean
}) {
  const [saveOpen, setSaveOpen] = useState(false)
  const resultId = new URLSearchParams(window.location.search).get('resultId')
  // An explicit result address must never inherit preview numbers or prototype identities.
  if (resultId !== null) return <PublicResultReport resultId={resultId} />
  return (
    <>
      <ResultReportContent
        data={demoAnalysisComparison}
        onEdit={onEdit}
        hideTopEdit={hideTopEdit}
        onSave={() => setSaveOpen(true)}
      />
      <SavePlanDialog
        open={saveOpen}
        onClose={() => setSaveOpen(false)}
        target={{
          businessId: demoAnalysisComparison.businessId,
          storeId: demoAnalysisComparison.storeId,
          scenarioId: '',
          resultId: demoAnalysisComparison.plan.id,
          ifMatch: '',
          runType: demoAnalysisComparison.runType,
          isSample: true,
          stale: false,
        }}
      />
    </>
  )
}
