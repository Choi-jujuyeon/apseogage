/**
 * CARD-10 어댑터 자리. 계약은 `REVIEW` 이고 `classification` 필드는 2026-09-10 제안(미승인)이다.
 * 이 파일이 승인·연동 완료를 뜻하지 않는다. 화면은 `CardClassifier` 타입만 알고, 실제 주입은
 * 인증·사업장 맥락이 있는 곳에서 한다 (features/dashboard/README.md 의 연동 절차와 같다).
 */
import type { CardCategoryCode, EffectType } from '@/entities/scenario-card'
import { ApiError, apiFetch } from '@/shared/api'
import type { CardClassification, CardClassifier } from './model'

/** CARD-10 응답 중 이 어댑터가 읽는 부분. 전체 DTO 가 아니다. */
interface Card10Response {
  status: 'AVAILABLE' | 'UNAVAILABLE'
  classification?: {
    suggestedCategory: CardCategoryCode
    suggestedEffectType: EffectType
    limitations?: string[]
  } | null
}

export interface ClassifierContext {
  businessId: string
  storeId: string
  /** 매장 소유 Twin Snapshot 버전. 응답 근거 시점이다. */
  twinVersion: number
}

/** 없는 동안 쓰는 어댑터 — 항상 `UNAVAILABLE`. 로컬 규칙 경로를 그대로 탄다. */
export const unavailableClassifier: CardClassifier = async () => null

export const createCard10Classifier =
  ({ businessId, storeId, twinVersion }: ClassifierContext): CardClassifier =>
  async ({ title, signal }): Promise<CardClassification | null> => {
    try {
      const res = await apiFetch<Card10Response>(
        `/businesses/${businessId}/stores/${storeId}/card-effect-recommendations`,
        {
          method: 'POST',
          signal,
          body: JSON.stringify({
            presetId: null,
            customTitle: title,
            directEffects: [],
            twinVersion,
            useExternalContext: false,
          }),
        },
      )
      const c = res.classification
      if (res.status !== 'AVAILABLE' || !c) return null
      return {
        category: c.suggestedCategory,
        effectType: c.suggestedEffectType,
        limitations: c.limitations ?? [],
      }
    } catch (error) {
      // 취소는 그대로 던진다 — 늦은 응답 폐기와 구분한다. 그 밖의 API 오류는 UNAVAILABLE 이다.
      if (error instanceof DOMException && error.name === 'AbortError') throw error
      if (error instanceof ApiError) return null
      throw error
    }
  }
