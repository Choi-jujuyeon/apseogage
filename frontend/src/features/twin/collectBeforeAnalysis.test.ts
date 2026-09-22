import { beforeEach, expect, it, vi } from 'vitest'
import { collectBeforeAnalysis } from './collectBeforeAnalysis'
import { dataSourceApi } from '@/features/data-sources/api'
import { heldCardApi } from '@/features/held-cards/api'
vi.mock('@/features/data-sources/api', () => ({
  dataSourceApi: { list: vi.fn(), detail: vi.fn(), sync: vi.fn() },
}))
vi.mock('@/features/held-cards/api', () => ({ heldCardApi: { syncJob: vi.fn() } }))
const source = (id: string) => ({
  dataSourceId: id,
  displayName: id,
  type: 'BANK_ACCOUNT',
  status: 'CONNECTED',
  adapterMode: 'REAL',
  recentSyncJobs: [],
})
beforeEach(() => {
  vi.resetAllMocks()
  sessionStorage.clear()
  vi.mocked(dataSourceApi.list).mockResolvedValue({
    sources: [source('bank'), source('card')],
  } as never)
  vi.mocked(dataSourceApi.detail).mockImplementation(async (_, id) => source(id) as never)
  vi.mocked(dataSourceApi.sync).mockImplementation(async (_, id) => ({
    jobId: id,
    status: 'QUEUED',
  }))
  vi.mocked(heldCardApi.syncJob).mockImplementation(
    async (_, id) =>
      ({
        jobId: id,
        requestedJobId: id,
        sources: [{ dataSourceId: id, status: 'SUCCEEDED', partial: false }],
      }) as never,
  )
})
it('collects all connected sources before resolving and skips successful sources on retry', async () => {
  const run = () => collectBeforeAnalysis('biz', 'request', new AbortController().signal, () => {})
  vi.mocked(heldCardApi.syncJob)
    .mockImplementationOnce(
      async () =>
        ({
          jobId: 'bank',
          requestedJobId: 'bank',
          sources: [{ dataSourceId: 'bank', status: 'SUCCEEDED', partial: false }],
        }) as never,
    )
    .mockRejectedValueOnce(new Error('network'))
  await expect(run()).rejects.toThrow('network')
  await run()
  expect(dataSourceApi.sync).toHaveBeenCalledTimes(2)
})
it('never marks partial collection complete', async () => {
  vi.mocked(heldCardApi.syncJob).mockResolvedValue({
    jobId: 'bank',
    requestedJobId: 'bank',
    sources: [{ dataSourceId: 'bank', status: 'SUCCEEDED', partial: true }],
  } as never)
  await expect(
    collectBeforeAnalysis('biz', 'request', new AbortController().signal, () => {}),
  ).rejects.toThrow(/일부/)
  expect(dataSourceApi.sync).toHaveBeenCalledTimes(1)
})
it('stops after cancellation without submitting another collection', async () => {
  const controller = new AbortController()
  controller.abort()
  await expect(
    collectBeforeAnalysis('biz', 'request', controller.signal, () => {}),
  ).rejects.toThrow()
  expect(dataSourceApi.sync).not.toHaveBeenCalled()
})

it('rejects a job belonging to another collection source',async()=>{vi.mocked(heldCardApi.syncJob).mockResolvedValue({requestedJobId:'bank',sources:[{dataSourceId:'other',status:'SUCCEEDED',partial:false}]} as never);await expect(collectBeforeAnalysis('biz','request',new AbortController().signal,()=>{})).rejects.toThrow(/대상/)});
it('skips uploaded files and disconnected sources',async()=>{vi.mocked(dataSourceApi.list).mockResolvedValue({sources:[{...source('file'),adapterMode:'FILE'},{...source('old'),status:'DISCONNECTED'}]} as never);await collectBeforeAnalysis('biz','request',new AbortController().signal,()=>{});expect(dataSourceApi.sync).not.toHaveBeenCalled()});
it('retains an uncertain intake key and uses a new key only after terminal failure',async()=>{vi.mocked(dataSourceApi.sync).mockRejectedValueOnce(new Error('uncertain'));const run=()=>collectBeforeAnalysis('biz','retry',new AbortController().signal,()=>{});await expect(run()).rejects.toThrow('uncertain');const first=vi.mocked(dataSourceApi.sync).mock.calls[0]![3];vi.mocked(heldCardApi.syncJob).mockResolvedValueOnce({requestedJobId:'bank',sources:[{dataSourceId:'bank',status:'FAILED',partial:false}]} as never);await expect(run()).rejects.toThrow(/실패/);expect(vi.mocked(dataSourceApi.sync).mock.calls[1]![3]).toBe(first);await run();expect(vi.mocked(dataSourceApi.sync).mock.calls[2]![3]).not.toBe(first)});

it('preserves seed initial collection even when previous history exists',async()=>{vi.mocked(dataSourceApi.list).mockResolvedValue({sources:[{...source('bank'),adapterMode:'MOCK',seedVersion:'2.0.0',collectedTo:'2026-09-01'}]} as never);await collectBeforeAnalysis('biz','seed',new AbortController().signal,()=>{});expect(dataSourceApi.sync).toHaveBeenCalledWith('biz','bank','INITIAL',expect.any(String))})
