import { money, type Twin } from './model'
import { TwinMoreLink } from './TwinReport'
import { daysBetween, daysLeftLabel, scheduledName, scheduledSubtitle, seoulDate, shortDate } from './scheduledView'
import styles from './twin.module.css'

type Scheduled = NonNullable<Twin['scheduledCashflows']>[number]

/** 앞으로 나갈 돈 · 앞으로 들어올 돈 카드 두 장. 행 이름은 분류 라벨이다 (scheduledView.ts 주석 참고). */
export function ScheduledCards({
  rows,
  baseDate,
  onPlanned,
}: {
  rows: Scheduled[]
  baseDate: string
  onPlanned?: () => void
}) {
  return (
    <div className={styles.scheduleCards}>
      <ScheduledCard
        title="앞으로 나갈 돈"
        direction="OUT"
        rows={rows}
        baseDate={baseDate}
        action={<TwinMoreLink onClick={onPlanned}>＋ 예정 추가</TwinMoreLink>}
      />
      <ScheduledCard title="앞으로 들어올 돈" direction="IN" rows={rows} baseDate={baseDate} />
    </div>
  )
}

function ScheduledCard({
  title,
  direction,
  rows,
  baseDate,
  action,
}: {
  title: string
  direction: 'IN' | 'OUT'
  rows: Scheduled[]
  baseDate: string
  action?: React.ReactNode
}) {
  const matches = rows.filter((row) => row.direction === direction)
  const sum = matches.reduce((acc, row) => acc + (row.amount ?? 0), 0)
  const sign = direction === 'OUT' ? '-' : '+'
  const signed = (amount: number) => `${sign}${money(amount)}`
  return (
    <section className={styles.scheduleCard} aria-label={title}>
      <div className={styles.scheduleHead}>
        <h3>{title}</h3>
        {action}
        {matches.length > 0 && (
          <strong className={direction === 'OUT' ? styles.moneyOut : styles.moneyIn}>
            {signed(sum)}
          </strong>
        )}
      </div>
      {matches.length ? (
        <ul className={styles.scheduleRows}>
          {matches.map((row, index) => {
            const date = row.expectedAt ? seoulDate(row.expectedAt) : undefined
            const subtitle = scheduledSubtitle(row.reconciliationStatus)
            return (
              <li key={row.scheduledCashflowId ?? index}>
                <span className={styles.scheduleWhen}>
                  <b>{date ? shortDate(date) : '날짜 확인 전'}</b>
                  {date && <small>{daysLeftLabel(daysBetween(baseDate, date))}</small>}
                </span>
                <span className={styles.scheduleWhat}>
                  <span>{scheduledName(row)}</span>
                  {subtitle && <small>{subtitle}</small>}
                </span>
                <strong className={direction === 'OUT' ? undefined : styles.moneyIn}>
                  {row.amount == null ? money(row.amount) : signed(row.amount)}
                </strong>
              </li>
            )
          })}
        </ul>
      ) : (
        <p className={styles.note}>
          현재 등록된 {direction === 'OUT' ? '지급' : '입금'} 예정이 없어요.
        </p>
      )}
    </section>
  )
}
