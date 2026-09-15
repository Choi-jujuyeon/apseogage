import { apiFetch, type components } from '@/shared/api'
type Schemas = components['schemas']
type GeneratedValidation = Schemas['ImportValidationResponse']
type GeneratedResult = Schemas['ImportResultResponse']
export type ImportType = GeneratedValidation['importType']
export type ImportPlatform = Schemas['ImportValidationRequest']['platform']
export type Validation = GeneratedValidation
export type ImportResult = GeneratedResult
export type Policy = Schemas['ImportIntakeRequest']['errorRowPolicy']
export interface ImportScope { userId: string; businessId: string; storeId: string }
export interface ImportApiConfig { importType: ImportType; platform: ImportPlatform }
export const DEFAULT_IMPORT_API_CONFIG: ImportApiConfig = { importType: 'DELIVERY_SETTLEMENT', platform: 'COUPANG_EATS' }
const base = (s: ImportScope) => `/businesses/${encodeURIComponent(s.businessId)}/stores/${encodeURIComponent(s.storeId)}/imports`
export const importApi = {
  validate(s: ImportScope, file: File, signal: AbortSignal, config: ImportApiConfig = DEFAULT_IMPORT_API_CONFIG) {
    const body = new FormData()
    body.append('file', file)
    body.append('importType', config.importType)
    body.append('platform', config.platform)
    return apiFetch<Validation>(`${base(s)}/validate`, { method: 'POST', body, signal })
  },
  accept(s: ImportScope, validationId: string, errorRowPolicy: Policy, key: string, signal: AbortSignal) {
    return apiFetch<Schemas['ImportAcceptanceResponse']>(base(s), { method: 'POST', body: JSON.stringify({ validationId, errorRowPolicy }), headers: { 'Idempotency-Key': key }, signal })
  },
  job(s: ImportScope, id: string, signal: AbortSignal) {
    return apiFetch<Schemas['ImportJobResponse']>(`/businesses/${encodeURIComponent(s.businessId)}/jobs/${encodeURIComponent(id)}`, { signal })
  },
  retry(s: ImportScope, id: string, key: string, signal: AbortSignal) {
    return apiFetch<Schemas['ImportRetryResponse']>(`/businesses/${encodeURIComponent(s.businessId)}/jobs/${encodeURIComponent(id)}/retry`, { method: 'POST', headers: { 'Idempotency-Key': key }, signal })
  },
  result(s: ImportScope, id: string, signal: AbortSignal) {
    return apiFetch<ImportResult>(`${base(s)}/${encodeURIComponent(id)}`, { signal })
  },
}
