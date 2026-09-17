import { useState, type ReactNode } from 'react'
import { money } from './model'
import { useTwin } from './useTwin'
import { RevenueForecast, TwinNotice, TwinSection, TwinMoreLink } from './TwinReport'
import styles from './twin.module.css'

function CashRow({ rows }: { rows: [string, number | null | undefined, string][] }) {
  return (
    <div className={styles.cashRow}>
      {rows.map(([label, value, note], i) => (
        <div key={label} className={styles.metric}>
          <span className={styles.note}>{label}</span>
          <strong
            style={{
              color:
                i === 0 ? 'var(--money-in)' : i === 1 ? 'var(--money-out)' : 'var(--text-title)',
            }}
          >
            {money(value)}
          </strong>
          <span className={styles.note}>{note}</span>
        </div>
      ))}
    </div>
  )
}
export function TwinDiagnosticSummary({ onFlow, summary }: { onFlow: () => void; summary?: ReactNode }) {
  const state = useTwin()
  const { twin } = state.data ?? {}
  const d = twin?.diagnostic
  const months = d?.analyzedMonths ?? []
  const max = Math.max(1, ...months.map((m) => Math.abs(m.cashIn ?? 0)))
  return (
    <>
      {summary ?? <div className={styles.insight}>
        <p className={styles.note}>
          {d?.analysisStart?.slice(0, 10) ?? '기간 확인 전'} ~{' '}
          {d?.analysisEnd?.slice(0, 10) ?? '확인 전'} 분석 요약
        </p>
        <h2>확인된 돈의 흐름을 살펴보세요.</h2>
        <p className={styles.note}>
          현금 예상과 위험 판단은 자료 부족으로 아직 제공되지 않아요. 관측된 계좌 자료가 전체 가게
          거래를 뜻하지는 않아요.
        </p>
      </div>}
      <TwinNotice state={state} />
      <TwinSection
        title={`${twin?.baseDate?.slice(0, 7) ?? '기준월'} 1일부터 분석 시점까지 관측된 돈`}
        note={`분석 기간 ${d?.analysisStart?.slice(0, 10) ?? '확인 전'} ~ ${d?.analysisEnd?.slice(0, 10) ?? '확인 전'} · 관측된 계좌 자료가 전체 가게 거래를 뜻하지는 않아요.`}
        right={<TwinMoreLink onClick={onFlow}>돈 흐름 보기</TwinMoreLink>}
      >
        <CashRow
          rows={[
            ['들어온 돈', d?.actualCashIn, '기준월 관측 누적'],
            ['나간 돈', d?.actualCashOut, '기준월 관측 누적'],
            ['남은 돈', d?.actualNetCashFlow, '기준월 관측 순현금흐름'],
            ['확인된 잔액', d?.currentCashBalance, '분석 시점 계좌 관측 · 가용 현금과 달라요'],
          ]}
        />
      </TwinSection>
      <TwinSection
        title="달마다 들어온 돈"
        note="분석 월별 계좌 관측 유입이에요. 미관측 월은 0원이 아닌 자료 부족으로 표시해요."
      >
        <div className={styles.bars}>
          {months.length ? (
            months.map((m) => (
              <div key={m.month} className={styles.bar}>
                <span>{money(m.cashIn)}</span>
                {m.cashIn != null && <i style={{ height: (Math.abs(m.cashIn) / max) * 104 }} />}
                <span>{m.month}</span>
              </div>
            ))
          ) : (
            <p className={styles.note}>자료 부족 · 관측된 월별 유입을 확인할 수 없어요.</p>
          )}
        </div>
      </TwinSection>
    </>
  )
}
export function TwinDiagnosticFlow() {
  const state = useTwin()
  const [selected, setSelected] = useState<string>()
  const d = state.data?.twin.diagnostic
  const months = d?.analyzedMonths ?? []
  const month = months.find((m) => m.month === selected) ?? months.at(-1)
  return (
    <>
      <TwinSection
        title="달마다 오간 돈 · 관측 자료"
        note="관측 범위의 합계이며 전체 가게 현금흐름은 자료가 부족해요."
      >
        <TwinNotice state={state} />
        <div style={{ display: 'flex', gap: 4, overflowX: 'auto' }}>
          {months.map((m) => (
            <button
              className={styles.month}
              key={m.month}
              onClick={() => setSelected(m.month)}
              aria-pressed={m === month}
            >
              {m.month}
              <br />
              {money(m.netCashFlow)}
            </button>
          ))}
        </div>
      </TwinSection>
      <div className={styles.insight}>
        <p className={styles.note}>지금 마음 편히 쓸 수 있는 돈</p>
        <strong style={{ font: '700 44px/1.1 var(--font-num)' }}>{money(d?.availableCash)}</strong>
        <p className={styles.note}>
          확인된 잔액 {money(d?.currentCashBalance)} · 남은 고정비 {money(d?.remainingFixedCost)} ·
          세금 준비금 {money(d?.taxReserve)}. 잔액을 가용 현금으로 대신 표시하지 않아요.
        </p>
      </div>
      <CashRow
        rows={[
          [`${month?.month ?? '선택 월'} 들어온 돈`, month?.cashIn, '계좌 관측'],
          ['나간 돈', month?.cashOut, '계좌 관측'],
          ['남은 돈', month?.netCashFlow, '계좌 관측 순현금흐름'],
          [
            '비교 기간',
            null,
            `완료된 비교 월 ${d?.completedComparisonMonths?.length ?? 0}개 · 평균 대비 증감 미제공`,
          ],
        ]}
      />
      <TwinSection
        title="앞으로 30일, 통장에 남는 돈"
        note="일별 예상 잔액과 위험 판단을 위한 자료가 부족해요."
      >
        <div className={styles.emptyChart}>
          <strong>자료 부족</strong>
        </div>
      </TwinSection>
      <div className={styles.columns}>
        <TwinSection title="앞으로 나갈 돈">
          <p className={styles.note}>확정 지급 일정의 완전성을 확인할 수 없어요.</p>
        </TwinSection>
        <TwinSection title="앞으로 들어올 돈">
          <p className={styles.note}>정산·입금 일정의 완전성을 확인할 수 없어요.</p>
        </TwinSection>
      </div>
      <TwinSection
        title="무엇에 쓰나요"
        note="선택한 분석 기준의 거래 상세는 아직 제공되지 않아요."
        right={<TwinMoreLink>자세히 확인하기</TwinMoreLink>}
      >
        <div className={styles.emptyChart}>
          <strong>자료 부족</strong>
        </div>
      </TwinSection>
      <RevenueForecast state={state} />
    </>
  )
}
