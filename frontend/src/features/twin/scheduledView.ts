/** 예정 수입·지출 카드 표시용 순수 계산. 날짜는 모두 서울 기준 YYYY-MM-DD 문자열로 다룬다. */
import { categoryLabels, type TransactionCategory } from '@/features/transaction-review/model'

export const seoulDate = (iso: string) =>
  new Date(iso).toLocaleDateString('sv-SE', { timeZone: 'Asia/Seoul' })

/** 'YYYY-MM-DD' → '9.16' */
export const shortDate = (date: string) =>
  `${Number(date.slice(5, 7))}.${Number(date.slice(8, 10))}`

/** 두 날짜 사이 일수. target 이 base 보다 뒤면 양수. */
export function daysBetween(base: string, target: string) {
  const utc = (d: string) =>
    Date.UTC(Number(d.slice(0, 4)), Number(d.slice(5, 7)) - 1, Number(d.slice(8, 10)))
  return Math.round((utc(target) - utc(base)) / 86_400_000)
}

export const daysLeftLabel = (days: number) => (days <= 0 ? '오늘' : `${days}일 뒤`)

/* 트윈 응답의 예정 항목에는 설명·거래처가 없다(gateway TwinResponses.Scheduled).
   그래서 이름은 분류 라벨, 부제는 기존 목록의 문구를 그대로 쓴다 (S15P21A308-491). */
export const scheduledSubtitle = (status?: string) =>
  status === 'UNMATCHED' ? '등록된 예정 금액' : '등록된 예정 금액 · 정산 확인 필요'

/* POS 매출에서 만든 정산 입금 예정은 저장 분류가 항상 UNKNOWN 이다
   (SettlementExpectationNormalizer · BR-004). 저장값은 두고 화면 이름만 뜻이 맞게 적는다. */
export const scheduledName = (row: { source?: string; direction?: string; category?: string }) =>
  row.source === 'POS' && row.direction === 'IN'
    ? '카드 매출 정산'
    : (categoryLabels[row.category as TransactionCategory] ?? '기타')
