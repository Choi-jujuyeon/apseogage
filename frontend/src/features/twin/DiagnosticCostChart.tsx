import { categoryLabels } from '@/features/transaction-review/model'
import { money, type TwinDiagnostic } from './model'
import styles from './twin.module.css'

export function DiagnosticCostChart({
  diagnostic: d,
  label = '월평균 지출의 분류별 구성',
  emptyLabel,
}: {
  diagnostic?: TwinDiagnostic
  label?: string
  emptyLabel?: string
}) {
  const rows = d?.monthlyAverageCashOutByCategory
  if (rows == null)
    return (
      <div className={styles.emptyChart}>
        <p className={styles.note}>
          {rows === null
            ? d?.monthlyAverageCashOut != null
              ? '저장된 분석에서 비용 분류의 집계 근거를 확인할 수 없어요.'
              : '비용 구성을 계산할 완료 월이 없어요.'
            : '분류별 집계 미제공'}
        </p>
      </div>
    )
  if (!rows.length)
    return (
      <div className={styles.emptyChart}>
        <p className={styles.note}>
          {emptyLabel ??
            (d?.monthlyAverageCashOut === 0
              ? '완료된 달에 나간 돈이 없어요.'
              : '비용 집계를 확인할 수 없어요.')}
        </p>
      </div>
    )
  const total = d?.monthlyAverageCashOut
  const max = Math.max(1, ...rows.map((row) => row.monthlyAverage))
  return (
    <div className={styles.chartScroll}>
      <div
        className={styles.costBars}
        style={{ minWidth: rows.length * 88 }}
        role="list"
        aria-label={label}
      >
        {rows.map((row, i) => (
          <div
            className={styles.costBar}
            key={row.category}
            role="listitem"
            aria-label={`${categoryLabels[row.category]} ${money(row.monthlyAverage)}`}
          >
            <strong>
              {total != null && total > 0
                ? `${Math.round((row.monthlyAverage / total) * 100)}%`
                : '비중 확인 전'}
            </strong>
            <span
              className={styles.costFill}
              style={{
                height: Math.max(2, Math.round((row.monthlyAverage / max) * 140)),
                background: i === 0 ? 'var(--ink-900)' : 'var(--ink-300)',
              }}
            />
            <span>{categoryLabels[row.category]}</span>
            <small title={money(row.monthlyAverage)}>
              {(row.monthlyAverage / 10000).toLocaleString('ko-KR', { maximumFractionDigits: 2 })}만
            </small>
          </div>
        ))}
      </div>
    </div>
  )
}
