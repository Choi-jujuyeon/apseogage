import { apiFetch, ApiError, type components } from '@/shared/api'
import {
  checkedBaseline,
  checkedTwin,
  validVersion,
  type Baseline,
  type Twin,
  type TwinJob,
  type TwinScope,
} from './model'
import {
  JobReadError,
  type JobAdapter,
  type JobScope,
  type JobSnapshot,
} from '@/features/job-status/model'

const storePath = (s: TwinScope) =>
  `/businesses/${encodeURIComponent(s.businessId)}/stores/${encodeURIComponent(s.storeId)}`
const jobPath = (s: TwinScope, id: string) =>
  `/businesses/${encodeURIComponent(s.businessId)}/jobs/${encodeURIComponent(id)}`
export const twinApi = {
  current: async (s: TwinScope, signal?: AbortSignal) =>
    checkedTwin(await apiFetch<Twin>(`${storePath(s)}/twins/current`, { signal }), s),
  version: async (s: TwinScope, v: number, signal?: AbortSignal) =>
    checkedTwin(await apiFetch<Twin>(`${storePath(s)}/twins/${v}`, { signal }), s, v),
  baseline: async (s: TwinScope, v: number, signal?: AbortSignal) =>
    checkedBaseline(
      await apiFetch<Baseline>(`${storePath(s)}/baseline?twinVersion=${v}&include=monthly`, {
        signal,
      }),
      s,
      v,
    ),
  latestJob: async (s: TwinScope, signal?: AbortSignal) => {
    try {
      return await apiFetch<TwinJob>(`${storePath(s)}/twins/build-job`, { signal })
    } catch (e) {
      if (e instanceof ApiError && e.status === 404 && e.body.code === 'JOB_NOT_FOUND') return null
      throw e
    }
  },
  job: (s: TwinScope, id: string, signal?: AbortSignal) =>
    apiFetch<TwinJob>(jobPath(s, id), { signal }),
  create: (s: TwinScope, key: string, signal?: AbortSignal) =>
    apiFetch<components['schemas']['TwinAcceptanceResponse']>(`${storePath(s)}/twins`, {
      method: 'POST',
      headers: { 'Idempotency-Key': key },
      body: JSON.stringify({ reason: 'INITIAL' }),
      signal,
    }),
  retry: (s: TwinScope, id: string, key: string, signal?: AbortSignal) =>
    apiFetch<components['schemas']['TwinAcceptanceResponse']>(`${jobPath(s, id)}/retry`, {
      method: 'POST',
      headers: { 'Idempotency-Key': key },
      signal,
    }),
}
export const buildScope = (s: TwinScope): JobScope => ({
  ...s,
  kind: 'INITIAL_SYNC',
  contextKey: 'manual-twin-build',
})
export function projectJob(job: TwinJob, scope: JobScope): JobSnapshot {
  if (
    !job ||
    job.type !== 'TWIN_BUILD' ||
    !job.jobId ||
    !['QUEUED', 'RUNNING', 'FAILED', 'SUCCEEDED'].includes(job.status ?? '') ||
    typeof job.retryable !== 'boolean' ||
    (job.status === 'SUCCEEDED' &&
      (job.resultRef?.type !== 'TWIN' || !validVersion(job.resultRef.twinVersion)))
  )
    throw new JobReadError('INVALID_RESPONSE')
  return {
    scope,
    jobId: job.jobId,
    status: job.status as JobSnapshot['status'],
    retryable: job.retryable,
    currentStepLabel: '저장된 자료로 분석 만들기',
    count: null,
    staleInput: job.staleTwin === true,
    failureReason: job.status === 'FAILED' ? 'UNAVAILABLE' : null,
    result:
      job.status === 'SUCCEEDED' ? { kind: 'TWIN', id: String(job.resultRef!.twinVersion) } : null,
    steps: [
      '주문·결제 자료',
      '계좌 거래 자료',
      '카드 결제 자료',
      '거래 대사',
      '거래 분류',
      '반복 흐름',
    ].map((title, i) => ({
      id: String(i),
      title,
      caption: '이번 분석은 이미 저장된 자료를 사용해요. 개별 수집 단계 상태는 제공되지 않아요.',
      status: null,
      count: null,
    })),
  }
}
export const twinJobAdapter: JobAdapter = {
  restore: async (s, signal) => {
    const job = await twinApi.latestJob(s, signal)
    return job ? projectJob(job, s) : null
  },
  read: async (s, id, signal) => projectJob(await twinApi.job(s, id, signal), s),
  retry: async (s, id, key, signal) => {
    const accepted = await twinApi.retry(s, id, key, signal)
    if (accepted.type !== 'TWIN_BUILD' || !accepted.jobId || accepted.retryOfJobId !== id)
      throw new JobReadError('INVALID_RESPONSE')
    return {
      job: projectJob(await twinApi.job(s, accepted.jobId, signal), s),
      retryOfJobId: accepted.retryOfJobId,
    }
  },
}
