import { useRef } from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import { create } from 'zustand'
import { ApiError } from '@/shared/api'
import { businessApi, type BusinessCreateRequest, type BusinessResponse, type BusinessSummary } from './api'

/**
 * 선택한 사업장 (FR-AUTH-005).
 *
 * **메모리에만 둔다.** 새로고침 뒤 복원과 전역 전파는 앱 셸(FE-002)이 한다 — 세션 복원과
 * 같은 시점에 일어나야 하는 일이라 여기서 먼저 저장소에 쓰면 두 곳이 어긋난다.
 */
export const useSelectedBusiness = create<{
  businessId: string | null
  select: (businessId: string) => void
  clear: () => void
}>((set) => ({
  businessId: null,
  select: (businessId) => set({ businessId }),
  clear: () => set({ businessId: null }),
}))

/** BIZ-04 목록. 온보딩은 이 결과가 비었는지로 "등록"과 "선택"을 가른다. */
export function useBusinesses() {
  return useQuery({
    queryKey: ['businesses'],
    queryFn: () => businessApi.list(),
    // 온보딩 중에는 방금 만든 사업장이 곧바로 보여야 한다.
    staleTime: 0,
  })
}

export type BusinessCreateInput = BusinessCreateRequest

/**
 * 사업장 생성 (BIZ-01). `Idempotency-Key` 는 **한 시도가 끝날 때까지** 유지한다 —
 * 네트워크 실패 뒤 재시도가 같은 키여야 사업장이 둘 생기지 않는다. 성공하거나 서버가
 * 계약 오류(4xx)로 답하면 다음 시도는 새 키다. `useSignup` 과 같은 규칙이다.
 */
export function useCreateBusiness() {
  const select = useSelectedBusiness((s) => s.select)
  const key = useRef<string | null>(null)
  return useMutation({
    mutationFn: async (input: BusinessCreateInput): Promise<BusinessResponse> => {
      key.current ??= crypto.randomUUID()
      try {
        const created = await businessApi.create(input, key.current)
        key.current = null
        // 만든 사업장이 곧바로 선택된 사업장이다 — 온보딩이 이어진다.
        select(created.businessId)
        return created
      } catch (error) {
        if (error instanceof ApiError && error.status < 500) key.current = null
        throw error
      }
    },
  })
}

/**
 * 최소 유지 희망 잔액 입력을 계약 값(원 단위 정수)으로 바꾼다.
 *
 * 사장님은 천 단위 구분자를 넣어 적는다. 숫자가 아니면 `null` 을 돌려주고 **0 으로 대체하지
 * 않는다** — 0 은 "잔액이 없어도 된다"는 뜻이라 빈 입력과 의미가 다르다. 판정은 서버가 한다.
 */
export function parseReserveAmount(raw: string): number | null {
  const digits = raw.replace(/[\s,]/g, '')
  if (!digits || !/^\d+$/.test(digits)) return null
  const value = Number(digits)
  return Number.isSafeInteger(value) ? value : null
}

/** 입력 중에도 천 단위로 끊어 보여준다. 값 자체는 `parseReserveAmount` 가 정한다. */
export function formatReserveAmount(raw: string): string {
  const value = parseReserveAmount(raw)
  return value === null ? raw : value.toLocaleString('ko-KR')
}

/** 목록 항목의 역할 표시. 계약 밖 값이 와도 화면이 비지 않게 원문을 그대로 보여준다. */
export function roleLabel(role: BusinessSummary['role']): string {
  if (role === 'OWNER') return '사장님'
  if (role === 'MANAGER') return '관리자'
  if (role === 'STAFF') return '직원'
  return role
}
