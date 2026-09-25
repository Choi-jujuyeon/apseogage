import { useEffect, useState, type CSSProperties } from 'react'
import { useAlerts } from './useAlerts'
import type { Alert, AlertDetail } from './api'
import {
  alertDate,
  amountLabel,
  baselineSentence,
  metricLabel,
  ratioRuleSentence,
  ruleValue,
  percent,
  severityLabel,
  sourceValue,
  targetMessage,
  won,
} from './model'

const muted: CSSProperties = {
  font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)',
  color: 'var(--text-muted)',
}
const alertButton: CSSProperties = {
  all: 'unset',
  cursor: 'pointer',
  font: 'var(--fw-bold) var(--fs-xs)/1.5 var(--font-ui)',
  color: 'var(--brand)',
}
export function AlertStatus({
  enabled,
  pending,
  error,
  retry,
}: {
  enabled: boolean
  pending: boolean
  error: boolean
  retry: () => void
}) {
  if (!enabled) return <span style={muted}>로그인 후 가게를 선택해 주세요.</span>
  if (pending)
    return (
      <span role="status" style={muted}>
        알림을 불러오는 중이에요.
      </span>
    )
  if (error)
    return (
      <span role="alert" style={muted}>
        알림을 불러오지 못했어요.{' '}
        <button type="button" style={alertButton} onClick={retry}>
          다시 시도
        </button>
      </span>
    )
  return null
}

function SourceDetail({ data }: { data: AlertDetail }) {
  // 변화 줄에 이미 보인 전후 금액은 근거 목록에서 다시 적지 않는다.
  const shown = new Set(
    data.changes.filter((c) => c.unit === 'KRW').flatMap((c) => [c.before, c.after]),
  )
  const evidence = data.evidence.filter((item) => !shown.has(item.amount))
  const baseline = data.detector
    ? baselineSentence(data.detector.baselineWindow, data.detector.sampleCount)
    : '평소 값과 비교한 추가 정보는 없어요.'
  const target = targetMessage(data.relatedRef)
  return (
    <div
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: 10,
        borderTop: '1px solid var(--line-soft)',
        paddingTop: 12,
      }}
    >
      <span style={{ ...muted, fontWeight: 700 }}>알림이 만들어진 시점의 근거</span>
      {data.changes.map((change, index) => (
        <span key={index} style={muted}>
          {metricLabel(change.metric)}:{' '}
          <strong>
            {sourceValue(change.before, change.unit)} → {sourceValue(change.after, change.unit)}
          </strong>
        </span>
      ))}
      {evidence.map((item, index) => (
        <span key={index} style={muted}>
          {item.label}: {won(item.amount)}
        </span>
      ))}
      {!data.changes.length && !evidence.length && (
        <span style={muted}>추가 근거 자료는 제공되지 않았어요.</span>
      )}
      <span style={muted}>알림 기준</span>
      {data.appliedRule.conditions.map((condition, index) => {
        const ratio =
          condition.unit === 'RATIO' &&
          !['MATERIAL_COST_RATIO', 'EXPENSE_AMOUNT'].includes(condition.metric)
            ? ratioRuleSentence(condition.operator, condition.value)
            : null
        return (
          <span key={index} style={muted}>
            {ratio ?? (
              <>
                {metricLabel(condition.metric)} ·{' '}
                {condition.operator === 'NOT_EQUAL' && condition.metric === 'SETTLEMENT_AMOUNT'
                  ? '예정액과 입금액이 다름'
                  : condition.operator === 'RELATIVE_DROP_AT_LEAST'
                  ? `${Math.round(Number(condition.value) * 1000) / 10}% 이상 감소`
                  : `${{ CHANGED_TO: '판정 변경', APPEARED: '새로 발생', MOVED_EARLIER: '더 이른 달로 변경', GREATER_THAN_OR_EQUAL: '이상', LESS_THAN_OR_EQUAL: '이하', NOT_EQUAL: '일치하지 않음' }[condition.operator]} ${ruleValue(condition.metric, condition.value, condition.unit)}`}
              </>
            )}
          </span>
        )
      })}
      {baseline && <span style={muted}>{baseline}</span>}
      {target && (
        <span role="status" style={muted}>
          {target}
        </span>
      )}
    </div>
  )
}

function AlertCard({ alert, alerts }: { alert: Alert; alerts: ReturnType<typeof useAlerts> }) {
  const color = alert.severity === 'INFO' ? '#1B62D4' : '#D92D20'
  const diff =
    alert.previousValue && alert.currentValue
      ? alert.currentValue.amount - alert.previousValue.amount
      : null
  const selected = alerts.selectedId === alert.alertId
  return (
    <div
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: 18,
        padding: 26,
        border: '1px solid var(--line)',
        boxSizing: 'border-box',
        minWidth: 0,
      }}
    >
      <span style={{ display: 'flex', alignItems: 'flex-start', gap: 11 }}>
        <span
          style={{
            width: 26,
            height: 26,
            flex: '0 0 auto',
            marginTop: 1,
            borderRadius: 13,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            background: color,
            color: 'var(--white)',
            font: 'var(--fw-bold) 13px/1 var(--font-ui)',
          }}
        >
          !
        </span>
        <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
          <button
            type="button"
            aria-expanded={selected}
            onClick={() => {
              alerts.selectAlert(selected ? null : alert.alertId)
              if (!selected && !alert.read) alerts.markRead.mutate(alert.alertId)
            }}
            style={{
              all: 'unset',
              cursor: 'pointer',
              font: '700 17px/1.45 var(--font-ui)',
              color: 'var(--text-title)',
              textWrap: 'pretty',
            }}
          >
            {alert.title}
          </button>
          <span style={{ display: 'flex', alignItems: 'center', gap: 7, flexWrap: 'wrap' }}>
            <span
              style={{
                padding: '2px 7px',
                border: '1px solid var(--brand)',
                font: 'var(--fw-bold) 10px/1.5 var(--font-ui)',
                color: 'var(--brand)',
              }}
            >
              {severityLabel(alert.severity)}
            </span>
            <span style={{ ...muted, fontSize: 11 }}>
              {alertDate(alert.createdAt)} · {alert.read ? '확인함' : '안 읽음'}
            </span>
            {!alert.read && (
              <button
                type="button"
                style={alertButton}
                disabled={alerts.markRead.isPending}
                onClick={() => alerts.markRead.mutate(alert.alertId)}
              >
                읽음으로 표시
              </button>
            )}
          </span>
        </span>
      </span>
      {(diff !== null || alert.changeRate != null) && (
        <span style={{ display: 'flex', alignItems: 'flex-end', gap: 14 }}>
          {diff !== null && (
            <span style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
              <span style={muted}>이전과 차이</span>
              <span
                style={{
                  font: '700 30px/1.1 var(--font-num)',
                  fontVariantNumeric: 'tabular-nums',
                  letterSpacing: '-.02em',
                  color,
                }}
              >
                {`${diff > 0 ? '+' : ''}${won(diff)}`}
              </span>
            </span>
          )}
          {alert.changeRate != null && (
            <span style={{ paddingBottom: 5, font: 'var(--fw-bold) 14px/1 var(--font-num)', color }}>
              {percent(alert.changeRate)}
            </span>
          )}
        </span>
      )}
      {(alert.previousValue || alert.currentValue) && (
        <span style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
          <span style={{ ...muted, fontWeight: 700 }}>이전 결과와 비교</span>
          <span
            style={{
              minHeight: 130,
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'center',
              gap: 10,
              borderBottom: '1px solid var(--line-soft)',
            }}
          >
            {alert.previousValue && (
              <span style={muted}>
                {`${amountLabel(alert.previousValue.label, '이전')}: ${won(alert.previousValue.amount)}`}
              </span>
            )}
            {alert.currentValue && (
              <span style={muted}>
                {`${amountLabel(alert.currentValue.label, '현재')}: ${won(alert.currentValue.amount)}`}
              </span>
            )}
          </span>
        </span>
      )}
      <span
        style={{
          display: 'flex',
          flexDirection: 'column',
          gap: 10,
          paddingTop: 4,
          borderTop: '1px solid var(--line-soft)',
        }}
      >
        <span
          style={{
            font: 'var(--fw-regular) var(--fs-sm)/1.7 var(--font-ui)',
            color: 'var(--text-body)',
            textWrap: 'pretty',
          }}
        >
          {alert.body}
        </span>
      </span>
      {selected && (
        <>
          <AlertStatus
            enabled={alerts.enabled}
            pending={alerts.detail.isPending}
            error={alerts.detail.isError}
            retry={() => void alerts.detail.refetch()}
          />
          {alerts.detail.data && !alerts.detail.isError && (
            <SourceDetail data={alerts.detail.data} />
          )}
        </>
      )}
    </div>
  )
}

export function AlertCards() {
  const [filter, setFilter] = useState('전체')
  const [page, setPage] = useState(0)
  const alerts = useAlerts({ ...(filter === '중요' ? { severity: 'WARNING,CRITICAL' } : {}), page })
  const totalPages = alerts.list.data?.page.totalPages
  useEffect(() => {
    if (alerts.list.isSuccess && totalPages != null && page > Math.max(0, totalPages - 1)) {
      setPage(Math.max(0, totalPages - 1))
    }
  }, [alerts.list.isSuccess, totalPages, page])
  const rows = alerts.list.isError ? [] : (alerts.list.data?.content ?? [])
  const missingSelected = alerts.selectedId && !rows.some((a) => a.alertId === alerts.selectedId)
  return (
    <>
      <div style={{ display: 'flex', gap: 18, alignItems: 'center' }}>
        {['전체', '중요'].map((label) => (
          <button
            key={label}
            type="button"
            aria-pressed={filter === label}
            style={{
              ...alertButton,
              color: filter === label ? 'var(--brand)' : 'var(--text-muted)',
            }}
            onClick={() => {
              setFilter(label)
              setPage(0)
            }}
          >
            {label}
          </button>
        ))}
        <button
          type="button"
          style={{ ...alertButton, marginLeft: 'auto' }}
          disabled={!alerts.list.data?.unreadCount || alerts.markAll.isPending}
          onClick={() => alerts.markAll.mutate()}
        >
          모두 읽음으로 표시
        </button>
      </div>
      <AlertStatus
        enabled={alerts.enabled}
        pending={alerts.list.isPending}
        error={alerts.list.isError}
        retry={() => void alerts.list.refetch()}
      />
      {alerts.readError && (
        <span role="alert" style={muted}>
          읽음 상태를 저장하지 못했어요. 다시 눌러 주세요.
        </span>
      )}
      {alerts.list.isSuccess && !rows.length && <span style={muted}>해당하는 알림이 없어요.</span>}
      <div
        className="notification-card-grid"
        style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}
      >
        {rows.map((alert) => (
          <AlertCard key={alert.alertId} alert={alert} alerts={alerts} />
        ))}
        {missingSelected && alerts.detail.data && (
          <AlertCard alert={alerts.detail.data} alerts={alerts} />
        )}
      </div>
      {missingSelected && !alerts.detail.data && (
        <AlertStatus
          enabled={alerts.enabled}
          pending={alerts.detail.isPending}
          error={alerts.detail.isError}
          retry={() => void alerts.detail.refetch()}
        />
      )}
      {(alerts.list.data?.page.totalPages ?? 0) > 1 && (
        <div style={{ display: 'flex', gap: 16 }}>
          <button
            type="button"
            style={alertButton}
            disabled={page === 0}
            onClick={() => setPage((p) => p - 1)}
          >
            이전
          </button>
          <span style={muted}>
            {page + 1} / {alerts.list.data?.page.totalPages}
          </span>
          <button
            type="button"
            style={alertButton}
            disabled={page + 1 >= (alerts.list.data?.page.totalPages ?? 0)}
            onClick={() => setPage((p) => p + 1)}
          >
            다음
          </button>
        </div>
      )}
    </>
  )
}

export function AlertPreview({ onOpen }: { onOpen: (id: string) => void }) {
  const alerts = useAlerts()
  return (
    <>
      <AlertStatus
        enabled={alerts.enabled}
        pending={alerts.list.isPending}
        error={alerts.list.isError}
        retry={() => void alerts.list.refetch()}
      />
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 16 }}>
        {!alerts.list.isError &&
          alerts.list.data?.content.slice(0, 3).map((a) => (
            <button
              type="button"
              key={a.alertId}
              onClick={() => {
                alerts.selectAlert(a.alertId)
                onOpen(a.alertId)
              }}
              style={{
                all: 'unset',
                cursor: 'pointer',
                boxSizing: 'border-box',
                display: 'flex',
                flexDirection: 'column',
                gap: 8,
                padding: '18px 20px',
                border: '1px solid var(--line)',
              }}
            >
              <span style={muted}>
                {alertDate(a.createdAt)} · {severityLabel(a.severity)}
              </span>
              <span
                style={{
                  font: 'var(--fw-bold) var(--fs-sm)/1.5 var(--font-ui)',
                  color: 'var(--text-title)',
                }}
              >
                {a.title}
              </span>
              {a.changeRate != null && (
                <span
                  style={{
                    font: 'var(--fw-bold) 20px/1.2 var(--font-num)',
                    color: a.severity === 'INFO' ? '#1B62D4' : '#D92D20',
                  }}
                >
                  {percent(a.changeRate)}
                </span>
              )}
            </button>
          ))}
      </div>
      {alerts.list.isSuccess && !alerts.list.data.content.length && (
        <span style={muted}>해당하는 알림이 없어요.</span>
      )}
    </>
  )
}
