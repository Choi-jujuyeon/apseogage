import { Fragment, useEffect, useState, type ReactNode } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useSession } from '@/features/auth'
import { useSelectedBusiness } from '@/features/business'
import { dataSourceApi, type DataSource } from './api'
import { HeldCardHistory } from '@/features/held-cards/HeldCardHistory'
import { SourceSync } from './SourceSync'

export const DATA_SOURCE_MUTATION_REASON =
  '파일 자료는 연결 화면에서 새 파일을 올려 주세요. 이 화면의 직접 수집은 실제 계좌·보유 카드만 지원해요.'
type Manage = (stage: 'bank' | 'card', sourceId?: string) => void
type LineProps = {
  icon?: string
  label: string
  note?: ReactNode
  value?: string
  tone?: string
  action?: string
  onAction?: () => void
  disabled?: boolean
  reason?: string
}
type RenderLine = (props: LineProps) => ReactNode
const STATUS: Record<DataSource['status'], string> = {
  CONNECTING: '연결 중',
  CONNECTED: '연결됨',
  PARTIAL: '일부 수집',
  FAILED: '연결 실패',
  DISCONNECTED: '연결 해제됨',
}
const GAPS: Record<string, string> = {
  PROVIDER_LIMIT: '제공 기관의 기간 제한',
  CONNECTION_FAILED: '연결 실패',
  NO_SOURCE_DATA: '원본 자료 없음',
}
const MODE = { REAL: '실제 연결', MOCK: '연결 자료', FILE: '파일 자료' }
/** 파일 소스는 수집 대상이 아니라 DISCONNECTED 로 남는다. 가져오기에 성공했으면 연결된 것으로 보인다. */
const fileImported = (source: DataSource) => source.adapterMode === 'FILE' && !!source.lastSucceededAt
function evidence(source: DataSource) {
  return (
    <>
      {source.accountNumberMasked && (
        <>
          {source.accountNumberMasked}
          <br />
        </>
      )}
      {MODE[source.adapterMode]}
      <br />
      수집 기간 {source.collectedFrom ?? '미제공'} ~ {source.collectedTo ?? '미제공'} ·{' '}
      {source.transactionCount.toLocaleString('ko-KR')}건<br />
      마지막 성공 {source.lastSucceededAt ?? '아직 성공한 기록이 없어요'}
      {source.type === 'BANK_ACCOUNT' && source.currentBalance != null && (
        <>
          <br />
          현재 잔액 {source.currentBalance.toLocaleString('ko-KR')}원
        </>
      )}
      {source.collectionGaps.map((gap, i) => (
        <Fragment key={i}>
          <br />
          부족 기간 {gap.from} ~ {gap.to} · {GAPS[gap.reason] ?? gap.reason}
        </Fragment>
      ))}
      {source.error && (
        <>
          <br />
          {source.error.code} · {source.error.message}
          {source.error.hint ? ` · ${source.error.hint}` : ''}
        </>
      )}
    </>
  )
}
function SourceDetail({
  businessId,
  sourceId,
  userId,
  renderLine,
  onManage,
}: {
  businessId: string
  sourceId: string
  userId: string
  renderLine: RenderLine
  onManage?: Manage
}) {
  const cache = useQueryClient()
  const [confirming, setConfirming] = useState(false)
  const [collecting, setCollecting] = useState(false)
  const disconnect = useMutation({
    mutationFn: () => dataSourceApi.disconnect(businessId, sourceId),
    onSuccess: async () => {
      setConfirming(false)
      await Promise.all([
        cache.invalidateQueries({ queryKey: ['data-sources', userId, businessId] }),
        cache.invalidateQueries({ queryKey: ['data-source', userId, businessId, sourceId] }),
      ])
    },
  })
  const query = useQuery({
    queryKey: ['data-source', userId, businessId, sourceId],
    queryFn: ({ signal }) => dataSourceApi.detail(businessId, sourceId, signal),
    retry: false,
  })
  if (query.isError)
    return (
      <span role="alert">
        {renderLine({
          label: '상세 정보를 불러오지 못했어요',
          action: '다시 시도',
          onAction: () => {
            void query.refetch()
          },
        })}
      </span>
    )
  if (query.isPending)
    return <span role="status">{renderLine({ label: '상세 정보를 불러오는 중이에요' })}</span>
  return (
    <>
      {renderLine({ label: '수집 상세', note: evidence(query.data) })}
      {((query.data.adapterMode !== 'REAL' && !(query.data.adapterMode === 'MOCK' && query.data.type === 'HELD_CARD')) ||
        !['BANK_ACCOUNT', 'HELD_CARD'].includes(query.data.type)) &&
        renderLine({
          label: '직접 수집 안내',
          note: '이 화면의 직접 수집은 실제 계좌·보유 카드만 지원해요. 파일은 연결 화면에서 다시 올려 주세요.',
        })}
      {(query.data.adapterMode === 'REAL' || (query.data.adapterMode === 'MOCK' && query.data.type === 'HELD_CARD')) &&
        ['BANK_ACCOUNT', 'HELD_CARD'].includes(query.data.type) && (
          <>
            {query.data.status === 'DISCONNECTED' ||
            (query.data.type === 'BANK_ACCOUNT' && query.data.status === 'FAILED')
              ? renderLine({
                  label: '기존 자료를 보존하고 다시 연결',
                  action: '다시 연결',
                  disabled: !onManage || disconnect.isPending,
                  onAction: () =>
                    onManage?.(query.data.type === 'BANK_ACCOUNT' ? 'bank' : 'card', sourceId),
                })
              : query.data.status !== 'CONNECTING' && (
                  <SourceSync
                    businessId={businessId}
                    userId={userId}
                    source={query.data}
                    disabled={confirming || disconnect.isPending}
                    onBusy={setCollecting}
                    renderLine={renderLine}
                  />
                )}
          </>
        )}
      {query.data.type === 'HELD_CARD' && (
        <HeldCardHistory businessId={businessId} sourceId={sourceId} />
      )}
      {renderLine({
        label: '최근 수집 이력',
        note: query.data.recentSyncJobs?.length
          ? query.data.recentSyncJobs.map((job) => (
              <Fragment key={job.jobId}>
                {job.type} · {job.status} · {job.processedCount.toLocaleString('ko-KR')}건 ·{' '}
                {job.finishedAt ?? '완료 시각 없음'}
                <br />
              </Fragment>
            ))
          : '아직 수집 이력이 없어요',
      })}
      {disconnect.isError && (
        <span role="alert">연결을 해제하지 못했어요. 상태를 다시 확인하고 시도해 주세요.</span>
      )}
      {disconnect.isSuccess &&
        renderLine({
          label: '자료 보존 안내',
          note: disconnect.data.dataRetention.policy,
          value: `${disconnect.data.dataRetention.keptTransactions.toLocaleString('ko-KR')}건 보존`,
        })}
      {query.data.status !== 'DISCONNECTED' &&
        !confirming &&
        renderLine({
          label: '자료 연결 관리',
          action: '연결 해제',
          disabled: disconnect.isPending || collecting,
          onAction: () => {
            disconnect.reset()
            setConfirming(true)
          },
        })}
      {confirming && (
        <>
          {renderLine({
            label: '연결을 해제할까요?',
            note: '이미 수집한 자료는 보존되고 새로운 자료 수집은 멈춰요.',
            action: disconnect.isPending ? '해제 중' : '자료를 보존하고 해제',
            disabled: disconnect.isPending,
            onAction: () => disconnect.mutate(),
          })}
          {renderLine({
            label: '연결 유지',
            action: '해제 취소',
            disabled: disconnect.isPending,
            onAction: () => setConfirming(false),
          })}
        </>
      )}
    </>
  )
}

/** Reuse the approved MyPage Line layout, with independent account/POS group contents. */
export function DataSourceGroup({
  businessId,
  group,
  renderLine,
  onManage,
}: {
  businessId: string | null
  group: 'accounts' | 'sales' | 'held-cards'
  renderLine: RenderLine
  onManage?: Manage
}) {
  const userId = useSession((s) => s.user?.userId ?? null)
  const token = useSession((s) => s.accessToken)
  const enabled = !!userId && !!token && !!businessId
  const scope = `${userId}:${businessId}`
  const [expanded, setExpanded] = useState<{ scope: string; sourceId: string } | null>(null)
  useEffect(() => {
    const business = useSelectedBusiness.subscribe((next, prev) => {
      if (next.businessId !== prev.businessId) setExpanded(null)
    })
    const session = useSession.subscribe((next, prev) => {
      if (next.user?.userId !== prev.user?.userId || !next.accessToken) setExpanded(null)
    })
    return () => {
      business()
      session()
    }
  }, [])
  const query = useQuery({
    queryKey: ['data-sources', userId, businessId],
    queryFn: ({ signal }) => dataSourceApi.list(businessId!, signal),
    enabled,
    retry: false,
  })
  if (!enabled) return <>{renderLine({ label: '로그인 후 가게를 선택해 주세요' })}</>
  if (query.isError)
    return (
      <span role="alert">
        {renderLine({
          label: '자료 연결 정보를 불러오지 못했어요',
          action: '다시 시도',
          onAction: () => {
            void query.refetch()
          },
        })}
      </span>
    )
  if (query.isPending)
    return <span role="status">{renderLine({ label: '자료 연결 정보를 불러오는 중이에요' })}</span>
  const sources = query.data.sources.filter((source) =>
    group === 'accounts'
      ? source.type === 'BANK_ACCOUNT' || source.type === 'LOAN'
      : group === 'held-cards'
        ? source.type === 'HELD_CARD'
        : source.type !== 'BANK_ACCOUNT' && source.type !== 'LOAN' && source.type !== 'HELD_CARD',
  )
  return (
    <>
      {sources.length
        ? sources.map((source) => {
            const open = expanded?.scope === scope && expanded.sourceId === source.dataSourceId
            return (
              <Fragment key={source.dataSourceId}>
                {renderLine({
                  icon: group === 'accounts' ? 'money' : 'store',
                  label: source.displayName,
                  note: (
                    <>
                      {source.type === 'LOAN' && (
                        <>
                          대출 · 부채 자료
                          <br />
                        </>
                      )}
                      {source.accountNumberMasked ? `${source.accountNumberMasked} · ` : ''}
                      {MODE[source.adapterMode]}
                      <br />
                      마지막 성공 {source.lastSucceededAt ?? '아직 성공한 기록이 없어요'}
                    </>
                  ),
                  value: fileImported(source) ? STATUS.CONNECTED : STATUS[source.status] ?? source.status,
                  tone: source.status === 'CONNECTED' || fileImported(source) ? 'ok' : 'warn',
                  action: open ? '접기' : '자세히 보기',
                  onAction: () =>
                    setExpanded(open ? null : { scope, sourceId: source.dataSourceId }),
                })}
                {open && (
                  <SourceDetail
                    key={`${scope}:${source.dataSourceId}`}
                    userId={userId!}
                    businessId={businessId!}
                    sourceId={source.dataSourceId}
                    renderLine={renderLine}
                    onManage={onManage}
                  />
                )}
              </Fragment>
            )
          })
        : renderLine({
            icon: group === 'accounts' ? 'money' : 'store',
            label:
              group === 'accounts'
                ? '연결한 계좌가 없어요'
                : group === 'held-cards'
                  ? '연결한 보유 카드가 없어요'
                  : '연결한 POS·정산 자료가 없어요',
          })}
      {group === 'held-cards' && onManage
        ? renderLine({
            label: '자료 연결 관리',
            action: '카드 추가',
            onAction: () => onManage('card'),
          })
        : group === 'sales'
          ? renderLine({
              label: '자료 연결 관리',
              action: '지금 받기',
              disabled: true,
              reason: DATA_SOURCE_MUTATION_REASON,
            })
          : null}
    </>
  )
}
