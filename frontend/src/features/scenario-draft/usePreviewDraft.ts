import { useCallback, useEffect, useState } from 'react'
import { useStore } from 'zustand'
import { createScenarioDraftStore } from './scenarioDraftStore'
import type { Layout } from './layoutHistory'
import type { PreviewPlacement } from './previewPlacement'

/** Offline prototype input. Never a persisted scenario or a SIM/RES request. */
export interface PreviewDraftInput {
  picked: string[] | null
  amounts: Record<string, number>
  pickState: { mine: unknown[][]; chainEdit: Record<string, unknown> }
  spans: Layout['span'] | null
  plans: Record<string, { starts: number[]; len: number }> | null
  autos: Record<string, boolean> | null
  simType: string
  keepPct: number
  placement: (PreviewPlacement & { basis: string }) | null
}
export const createPreviewInput = (amounts: Record<string, number>): PreviewDraftInput => ({
  picked: null,
  amounts: structuredClone(amounts),
  pickState: { mine: [], chainEdit: {} },
  spans: null,
  plans: null,
  autos: null,
  simType: '지키기형',
  keepPct: 30,
  placement: null,
})

export function usePreviewDraft(amounts: Record<string, number>) {
  const [store] = useState(() =>
    createScenarioDraftStore(
      { userId: 'preview', businessId: 'preview', storeId: 'preview' },
      { name: '내 계획', input: createPreviewInput(amounts) },
    ),
  )
  const draft = useStore(store, (state) => state.draft)
  const update = useCallback(
    (patch: Partial<PreviewDraftInput>) => {
      store.getState().edit({ ...store.getState().draft.input, ...patch })
    },
    [store],
  )
  useEffect(() => {
    if (!draft.revision) return
    const warn = (event: BeforeUnloadEvent) => {
      event.preventDefault()
      event.returnValue = ''
    }
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [draft.revision])
  useEffect(() => () => store.getState().cancelLoad(), [store])
  return { draft, update, rename: store.getState().rename, reset: store.getState().reset }
}
