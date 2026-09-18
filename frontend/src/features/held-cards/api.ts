import { z } from 'zod'
import { apiFetch } from '@/shared/api'

const candidateSchema = z.object({ selectionToken: z.string().min(1), expiresAt: z.string(), issuerName: z.string(), cardName: z.string(), numberMasked: z.string(), withdrawalWeekday: z.number().int(), connectedSourceId: z.string().nullable(), connectionStatus: z.string().nullable() })
export type HeldCardCandidate = z.infer<typeof candidateSchema>
const candidatesSchema = z.object({ cards: z.array(candidateSchema), provenance: z.literal('EDUCATIONAL_PROVIDER') })
const connectionSchema = z.object({ dataSourceId: z.string().min(1), type: z.literal('HELD_CARD'), nextAction: z.literal('INITIAL_SYNC') })
const syncStateSchema = z.enum(['QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED', 'CANCELLED'])
const syncIntakeSchema = z.object({ jobId: z.string(), requestId: z.string(), type: z.enum(['INITIAL_SYNC', 'INCREMENTAL_SYNC']), status: syncStateSchema, acceptedAt: z.string() })
const syncStatusSchema = z.object({
  jobId: z.string(), requestedJobId: z.string(), type: z.enum(['INITIAL_SYNC', 'INCREMENTAL_SYNC']),
  status: syncStateSchema, partial: z.boolean(), acceptedAt: z.string(), completedAt: z.string().nullable().optional(),
  processedCount: z.number().int().nonnegative(),
  sources: z.array(z.object({ dataSourceId: z.string(), status: syncStateSchema, partial: z.boolean(), processedCount: z.number().int().nonnegative(), errorCode: z.string().nullable().optional(), retriable: z.boolean() })),
})
const transactionSchema = z.object({ transactionId: z.string(), date: z.string(), time: z.string(), merchantName: z.string().nullable(), categoryName: z.string().nullable(), amount: z.number().int().nonnegative(), status: z.string(), billed: z.boolean(), paymentStatus: z.string() })
const billSchema = z.object({ month: z.string(), week: z.number().int(), billingDate: z.string(), totalAmount: z.number().int().nonnegative(), status: z.string(), paymentDate: z.string().nullable(), paymentTime: z.string().nullable() })
const pageSchema = <T extends z.ZodType>(item: T) => z.object({ dataSourceId: z.string(), items: z.array(item), page: z.number().int(), size: z.number().int(), totalElements: z.number().int(), provenance: z.literal('EDUCATIONAL_PROVIDER'), coverageStatus: z.literal('UNKNOWN'), analysisApplied: z.literal(false) })
const root = (businessId: string) => `/businesses/${encodeURIComponent(businessId)}`
export const heldCardApi = {
  candidates: async (businessId: string, signal: AbortSignal) => candidatesSchema.parse(await apiFetch<unknown>(`${root(businessId)}/held-cards`, { signal })),
  connect: async (businessId: string, selectionToken: string, key: string, disconnectedSourceId?: string | null) => connectionSchema.parse(await apiFetch<unknown>(disconnectedSourceId ? `${root(businessId)}/data-sources/${encodeURIComponent(disconnectedSourceId)}/held-card-reconnection` : `${root(businessId)}/held-card-connections`, { method: 'POST', headers: { 'Idempotency-Key': key }, body: JSON.stringify({ selectionToken }) })),
  sync: async (businessId: string, sourceId: string, key: string) => syncIntakeSchema.parse(await apiFetch<unknown>(`${root(businessId)}/sync-jobs`, { method: 'POST', headers: { 'Idempotency-Key': key }, body: JSON.stringify({ syncType: 'INITIAL', dataSourceIds: [sourceId] }) })),
  syncJob: async (businessId: string, jobId: string, signal: AbortSignal) => syncStatusSchema.parse(await apiFetch<unknown>(`${root(businessId)}/sync-jobs/${encodeURIComponent(jobId)}`, { signal })),
  transactions: async (businessId: string, sourceId: string, signal: AbortSignal) => pageSchema(transactionSchema).parse(await apiFetch<unknown>(`${root(businessId)}/data-sources/${encodeURIComponent(sourceId)}/held-card-transactions`, { signal })),
  bills: async (businessId: string, sourceId: string, signal: AbortSignal) => pageSchema(billSchema).parse(await apiFetch<unknown>(`${root(businessId)}/data-sources/${encodeURIComponent(sourceId)}/held-card-bills`, { signal })),
}
