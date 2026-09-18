import { useQuery } from '@tanstack/react-query'
import { heldCardApi } from './api'
import { useSession } from '@/features/auth'

export function HeldCardHistory({ businessId, sourceId }: { businessId: string; sourceId: string }) {
  const userId = useSession(s => s.user?.userId ?? null)
  const authenticated = useSession(s => !!s.accessToken)
  const enabled = !!userId && authenticated
  const approvals = useQuery({ queryKey: ['held-card-approvals', userId, businessId, sourceId], queryFn: ({ signal }) => heldCardApi.transactions(businessId, sourceId, signal), enabled, retry: false })
  const bills = useQuery({ queryKey: ['held-card-bills', userId, businessId, sourceId], queryFn: ({ signal }) => heldCardApi.bills(businessId, sourceId, signal), enabled, retry: false })
  if (!enabled) return <span role="status">로그인 후 가게를 선택해 주세요.</span>
  if (approvals.isPending || bills.isPending) return <span role="status">저장된 카드 내역을 불러오는 중이에요.</span>
  if (approvals.isError || bills.isError) return <span role="alert">저장된 카드 내역을 불러오지 못했어요. <button onClick={() => { void approvals.refetch(); void bills.refetch() }}>다시 시도</button></span>
  return <div>
    <p>교육용 금융망 자료 · 확보 범위 미확인 · 분석 미반영</p>
    <strong>승인 내역 · 현금 출금 아님</strong>
    <p>표시 {approvals.data.items.length}건 / 저장 {approvals.data.totalElements}건</p>
    {approvals.data.items.length ? approvals.data.items.map(row => <p key={row.transactionId}>{row.date} · {row.merchantName ?? '가맹점 미제공'} · {row.amount.toLocaleString('ko-KR')}원 · {row.status}</p>) : <p>저장된 승인 내역이 없어요.</p>}
    <strong>청구 내역 · 출금 계좌 미확인</strong>
    <p>표시 {bills.data.items.length}건 / 저장 {bills.data.totalElements}건</p>
    {bills.data.items.length ? bills.data.items.map(row => <p key={`${row.month}:${row.week}`}>{row.month} {row.week}주 · {row.totalAmount.toLocaleString('ko-KR')}원 · 지급일 {row.paymentDate ?? '미제공'}</p>) : <p>저장된 청구 내역이 없어요. 청구액과 지급일을 추정하지 않아요.</p>}
  </div>
}
