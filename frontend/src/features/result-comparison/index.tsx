import { ResultReportContent } from './ResultReport'
import { demoComparison } from './sample'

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
  return <ResultReportContent data={demoComparison} onEdit={onEdit} hideTopEdit={hideTopEdit} />
}
