import { create } from 'zustand'

/**
 * 시나리오 편집기 초안 상태.
 *
 * FR-SCN-015: 최대 6개의 독립 초안을 관리한다.
 * FR-SCN-016: 이름 변경·전환·임시 저장이 가능하고 재접속 후에도 유지된다.
 *
 * Phase 1 은 뼈대만 둔다. 카드·타임라인은 이후 Phase 에서 붙인다.
 */

export const MAX_DRAFTS = 6

export interface ScenarioDraft {
  id: string
  name: string
}

interface ScenarioDraftState {
  drafts: ScenarioDraft[]
  activeDraftId: string | null
  addDraft: (draft: ScenarioDraft) => boolean
  selectDraft: (id: string) => void
}

export const useScenarioDraftStore = create<ScenarioDraftState>((set, get) => ({
  drafts: [],
  activeDraftId: null,
  addDraft: (draft) => {
    if (get().drafts.length >= MAX_DRAFTS) return false
    set((s) => ({ drafts: [...s.drafts, draft], activeDraftId: draft.id }))
    return true
  },
  selectDraft: (id) => set({ activeDraftId: id }),
}))
