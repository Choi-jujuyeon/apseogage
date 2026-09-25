import { dataSourceApi } from '@/features/data-sources/api'
import { heldCardApi } from '@/features/held-cards/api'
const wait = (signal: AbortSignal) =>
  new Promise<void>((resolve, reject) => {
    signal.throwIfAborted()
    const abort = () => {
      clearTimeout(timer)
      reject(signal.reason)
    }
    const timer = setTimeout(() => {
      signal.removeEventListener('abort', abort)
      resolve()
    }, 1000)
    signal.addEventListener('abort', abort, { once: true })
  })
/** The request receipt survives retries; completed sources are never collected twice. */
export async function collectBeforeAnalysis(
  businessId: string,
  requestId: string,
  signal: AbortSignal,
  progress: (label: string) => void,
) {
  signal.throwIfAborted()
  const { sources } = await dataSourceApi.list(businessId, signal)
  signal.throwIfAborted()
  const targets = sources.filter(
    // Only provider-collected kinds have a sync job. Imported sources (POS files, seed settlement
    // statements) arrive through imports and are routed to bank collection if synced.
    (s) =>
      s.adapterMode !== 'FILE' &&
      ['BANK_ACCOUNT', 'HELD_CARD', 'LOAN'].includes(s.type) &&
      ['CONNECTED', 'PARTIAL', 'FAILED'].includes(s.status),
  )
  for (const source of targets) {
    signal.throwIfAborted()
    const receiptKey =
      'apseogage:collection:' + requestId + ':' + businessId + ':' + source.dataSourceId
    const saved = sessionStorage.getItem(receiptKey)
    let receipt: { key: string; type: 'INITIAL' | 'INCREMENTAL'; jobId?: string; done?: boolean } =
      saved
        ? JSON.parse(saved)
        : {
            key: crypto.randomUUID(),
            type: source.adapterMode === 'MOCK' && source.seedVersion ? 'INITIAL' : source.lastSucceededAt || source.collectedTo ? 'INCREMENTAL' : 'INITIAL',
          }
    if (receipt.done) continue
    progress(source.displayName + ' 거래를 가져오고 있어요')
    if (!receipt.jobId) {
      const detail = await dataSourceApi.detail(businessId, source.dataSourceId, signal)
      signal.throwIfAborted()
      const running = detail.recentSyncJobs?.find((j) => ['QUEUED', 'RUNNING'].includes(j.status))
      sessionStorage.setItem(receiptKey, JSON.stringify(receipt))
      receipt.jobId =
        running?.jobId ??
        (await dataSourceApi.sync(businessId, source.dataSourceId, receipt.type, receipt.key)).jobId
      signal.throwIfAborted()
      sessionStorage.setItem(receiptKey, JSON.stringify(receipt))
    }
    for (;;) {
      const job = await heldCardApi.syncJob(businessId, receipt.jobId!, signal)
      signal.throwIfAborted()
      const matches = job.sources.filter((s) => s.dataSourceId === source.dataSourceId)
      const own = matches[0]
      if (job.requestedJobId !== receipt.jobId || matches.length !== 1 || !own)
        throw new Error('거래 수집 대상을 확인하지 못했어요.')
      // A seed fixture covers a fixed period, so an INITIAL request beyond it is always partial
      // and a retry returns the same rows. Only real providers must retry a partial collection.
      const seedPeriodLimited = source.adapterMode === 'MOCK' && !!source.seedVersion
      if (own.status === 'SUCCEEDED' && (!own.partial || seedPeriodLimited)) {
        receipt.done = true
        sessionStorage.setItem(receiptKey, JSON.stringify(receipt))
        break
      }
      if (['FAILED', 'CANCELLED', 'SUCCEEDED'].includes(own.status)) {
        sessionStorage.setItem(
          receiptKey,
          JSON.stringify({ key: crypto.randomUUID(), type: receipt.type }),
        )
        throw new Error(
          source.displayName +
            (own.partial
              ? ' 거래가 일부만 수집됐어요. 다시 시도해 주세요.'
              : ' 거래 수집에 실패했어요. 다시 시도해 주세요.'),
        )
      }
      await wait(signal)
    }
  }
}
