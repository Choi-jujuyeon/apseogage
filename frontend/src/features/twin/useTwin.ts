import { useQuery } from '@tanstack/react-query'
import { useSession } from '@/features/auth/session'
import { businessApi, useSelectedBusiness } from '@/features/business'
import { twinApi } from './api'
import { type TwinScope } from './model'
import { versionCursor } from './selection'

export function useTwinScope(enabled = true) {
  const userId = useSession((s) => s.user?.userId)
  const authenticated = useSession((s) => !!s.accessToken)
  const businessId = useSelectedBusiness((s) => s.businessId)
  const businesses = useQuery({
    queryKey: ['twin-businesses', userId, businessId],
    queryFn: ({ signal }) => businessApi.listAll(signal),
    enabled: enabled && authenticated && !!userId && !!businessId,
    retry: false,
    staleTime: 30_000,
  })
  const storeId = businesses.data?.content?.find((b) => b.businessId === businessId)?.primaryStoreId
  const scope: TwinScope | undefined =
    enabled && authenticated && userId && businessId && storeId && !businesses.error
      ? { userId, businessId, storeId }
      : undefined
  return {
    scope,
    businesses,
    pending: enabled && authenticated && !!businessId && businesses.isPending,
  }
}
export function useTwin(enabled = true) {
  const context = useTwinScope(enabled)
  const { scope } = context
  const version = scope ? versionCursor(scope) : undefined
  const query = useQuery({
    queryKey: ['twin', scope?.userId, scope?.businessId, scope?.storeId, version ?? 'current'],
    enabled: !!scope,
    retry: false,
    queryFn: async ({ signal }) => {
      const twin =
        version === undefined
          ? await twinApi.current(scope!, signal)
          : await twinApi.version(scope!, version, signal)
      const baseline = await twinApi.baseline(scope!, twin.twinVersion!, signal)
      signal.throwIfAborted()
      if (twin.asOf !== baseline.asOf || twin.baseDate !== baseline.baseDate)
        throw new Error('분석 기준이 일치하지 않아요.')
      return { twin, baseline }
    },
  })
  const data = scope && !query.error ? query.data : undefined
  return {
    ...context,
    query,
    data,
    loading: context.pending || (!!scope && query.isPending),
    error: context.businesses.error || query.error,
    simulationReady:
      !!data &&
      !query.isFetching &&
      data.twin.simulationReady === true &&
      data.baseline.simulationReady === true,
    refresh: () => {
      if (context.businesses.error) void context.businesses.refetch()
      else void query.refetch()
    },
  }
}
