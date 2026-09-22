import { z } from 'zod'
import { apiFetch } from '@/shared/api'
import type { ReadScope } from '@/features/diagnostic-summary/api'
import type { Evaluation, HistoryPlan, HistorySnapshot } from './model'
const integer = z.number().int().refine(Number.isSafeInteger)
const month = z.string().regex(/^\d{4}-(0[1-9]|1[0-2])$/)
const instant = z.string().datetime({ offset: true })
const resultId = z.string().regex(/^res_[0-7][0-9A-HJKMNP-TV-Z]{25}$/)
const summary = z.object({
  resultId,
  twinVersion: integer.positive(),
  minimumMonthEndBalance: integer,
  firstCashGapMonth: month.nullable(),
  minimumMonthEndBalanceDelta: integer.nullable().optional(),
  cashGapChange: z.string().nullable().optional(),
})
const item = z.object({
  scenarioId: z.string().regex(/^scn_[0-7][0-9A-HJKMNP-TV-Z]{25}$/),
  name: z.string().min(1).max(40),
  status: z.enum(['SAVED', 'ACTIVE', 'ARCHIVED']),
  scenarioVersion: integer.positive(),
  savedAt: instant,
  savedEvaluation: summary,
  latestReevaluation: summary.nullable(),
  stale: z.boolean(),
  lastReevaluatedAt: instant.nullable(),
  cardTimeline: z.array(
    z.object({
      cardId: z.string(),
      title: z.string(),
      executionMonths: z.array(month),
      completed: z.boolean().nullable(),
    }),
  ),
})
// Older rows may predate RES-01 saved evidence. Keep them visible as an explicit
// unavailable count; never fabricate a result or let one such row hide valid plans.
const legacyItem = item.extend({
  savedAt: z.null(),
  savedEvaluation: z.null(),
  snapshotId: z.null(),
  latestReevaluation: z.null(),
  lastReevaluatedAt: z.null(),
})
const historyItem = z.union([item, legacyItem])
const pageSchema = z.object({
  content: z.array(historyItem),
  page: z.object({
    number: integer.nonnegative(),
    size: integer.positive(),
    totalElements: integer.nonnegative(),
    totalPages: integer.nonnegative(),
  }),
})
const reportSchema = z.object({
  resultId,
  basis: z.object({
    baseMonth: month,
    scenarioVersion: integer.positive(),
    twinVersion: integer.positive(),
  }),
  monthlyRisk: z.object({ minimumMonthEndBalance: integer, minimumMonthEndBalanceMonth: month }),
  summary: z.object({ endingBalance: integer }),
})
/** Complete explicit SAVED/ACTIVE pages; a page is never mislabeled as the entire history. */
export async function loadPublicHistory(
  scope: ReadScope,
  signal: AbortSignal,
): Promise<HistorySnapshot> {
  const base = `/businesses/${encodeURIComponent(scope.businessId)}/stores/${encodeURIComponent(scope.storeId)}`
  const rows: z.infer<typeof historyItem>[] = []
  for (const status of ['ACTIVE', 'SAVED'] as const) {
    let total: number | undefined
    let received = 0
    for (let page = 0; ; page++) {
      const data = pageSchema.parse(
        await apiFetch(
          `${base}/scenarios?status=${status}&page=${page}&size=20&includeEvaluationSummary=true&includeCardTimeline=true`,
          { signal },
        ),
      )
      if (
        data.page.number !== page ||
        data.page.size !== 20 ||
        data.content.some((p) => p.status !== status) ||
        (total !== undefined && total !== data.page.totalElements) ||
        data.page.totalPages !== Math.ceil(data.page.totalElements / 20)
      )
        throw new Error('History page mismatch')
      total = data.page.totalElements
      rows.push(...data.content)
      received += data.content.length
      if (page + 1 >= data.page.totalPages) {
        if (received !== total) throw new Error('Incomplete history')
        break
      }
      if (data.content.length !== 20) throw new Error('Incomplete history page')
    }
  }
  if (new Set(rows.map((p) => p.scenarioId)).size !== rows.length)
    throw new Error('History changed during pagination')
  const plans: HistoryPlan[] = []
  let unavailablePlans = 0
  for (const row of rows) {
    if (row.savedEvaluation === null || row.savedAt === null) {
      unavailablePlans++
      continue
    }
    const evaluate = async (
      value: z.infer<typeof summary>,
      evaluatedAt: string | null,
    ): Promise<Evaluation> => {
      const report = reportSchema.parse(
        await apiFetch(`${base}/simulation-results/${value.resultId}`, { signal }),
      )
      if (
        report.resultId !== value.resultId ||
        report.basis.scenarioVersion !== row.scenarioVersion ||
        report.basis.twinVersion !== value.twinVersion ||
        report.monthlyRisk.minimumMonthEndBalance !== value.minimumMonthEndBalance
      )
        throw new Error('Saved result basis mismatch')
      return {
        resultId: value.resultId,
        evaluatedAt,
        scenarioVersion: String(row.scenarioVersion),
        baseMonth: report.basis.baseMonth,
        riskResolution: 'MONTHLY',
        minimumBalance: value.minimumMonthEndBalance,
        minimumBalanceAt: report.monthlyRisk.minimumMonthEndBalanceMonth,
        endingBalance: report.summary.endingBalance,
      }
    }
    const saved = await evaluate(row.savedEvaluation, null)
    const latest = row.latestReevaluation
      ? await evaluate(row.latestReevaluation, row.lastReevaluatedAt)
      : null
    plans.push({
      scenarioId: row.scenarioId,
      name: row.name,
      status: row.status,
      scenarioVersion: String(row.scenarioVersion),
      baseMonth: saved.baseMonth,
      savedAt: row.savedAt,
      policyLabel: '저장 당시 기준',
      stale: row.stale,
      saved,
      latest,
      storedMinimumDelta: row.latestReevaluation?.minimumMonthEndBalanceDelta ?? null,
      cards: row.cardTimeline.map((card) => ({ ...card, amount: null })),
    })
  }
  return { businessId: scope.businessId, storeId: scope.storeId, isSample: false, plans, unavailablePlans }
}
