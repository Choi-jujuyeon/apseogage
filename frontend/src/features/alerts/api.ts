import { apiFetch } from '@/shared/api'
import type { components } from '@/shared/api/schema'

type Schemas = components['schemas']
export type Alert = Schemas['NotificationAlert']
export type AlertDetail = Schemas['NotificationAlertDetail']
export type AlertList = Schemas['NotificationAlertList']
export type AlertPreferences = Schemas['NotificationPreferences']
export type PreferenceInput = Pick<
  AlertPreferences,
  'autoReevaluationEnabled' | 'inAppAlertEnabled'
> & { typeSettings?: Partial<NonNullable<AlertPreferences['typeSettings']>> }
export type AlertFilters = { read?: boolean; severity?: string; type?: string; page?: number }
const base = (businessId: string) => `/businesses/${encodeURIComponent(businessId)}`
export const alertsApi = {
  list(businessId: string, filters: AlertFilters, signal: AbortSignal) {
    const query = new URLSearchParams({
      page: String(filters.page ?? 0),
      size: '20',
      sort: 'createdAt,desc',
    })
    for (const key of ['read', 'severity', 'type'] as const)
      if (filters[key] !== undefined) query.set(key, String(filters[key]))
    return apiFetch<AlertList>(`${base(businessId)}/alerts?${query}`, { signal })
  },
  detail: (businessId: string, id: string, signal: AbortSignal) =>
    apiFetch<AlertDetail>(`${base(businessId)}/alerts/${encodeURIComponent(id)}`, { signal }),
  read: (businessId: string, id: string, signal: AbortSignal) =>
    apiFetch<{ alertId: string; read: true; unreadCount: number }>(
      `${base(businessId)}/alerts/${encodeURIComponent(id)}`,
      { method: 'PATCH', body: JSON.stringify({ read: true }), signal, skipAuthRetry: true },
    ),
  readAll: (businessId: string, signal: AbortSignal) =>
    apiFetch<{ updatedCount: number; unreadCount: number }>(`${base(businessId)}/alerts/read-all`, {
      method: 'POST',
      body: '{}',
      signal,
      skipAuthRetry: true,
    }),
  preferences: (businessId: string, signal: AbortSignal) =>
    apiFetch<AlertPreferences>(`${base(businessId)}/notification-preferences`, { signal }),
  save: (businessId: string, input: PreferenceInput, signal: AbortSignal) =>
    apiFetch<Schemas['NotificationPreferenceUpdate']>(
      `${base(businessId)}/notification-preferences`,
      {
        method: 'PUT',
        body: JSON.stringify({ ...input, pushEnabled: false }),
        signal,
        skipAuthRetry: true,
      },
    ),
}
