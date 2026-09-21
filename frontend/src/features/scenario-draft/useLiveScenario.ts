import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError } from '@/shared/api'
import { scenarioEditorApi, type EditorScenario } from './scenarioEditorApi'
import type { DraftScope } from './scenarioDraftStore'

export function useLiveScenario(
  scope: DraftScope | undefined,
  twinVersion: number | undefined,
  active: boolean,
) {
  const client = useQueryClient()
  const key = ['scenario-draft', scope?.userId, scope?.businessId, scope?.storeId] as const
  const identity = JSON.stringify(key)
  const current = useRef(identity)
  useLayoutEffect(() => {
    current.current = identity
  }, [identity])
  const operation = useRef<AbortController | null>(null)
  const creation = useRef<{
    scope: string
    key: string
    body: { name: string; baseTwinVersion: number }
  } | null>(null)
  const [command, setCommand] = useState<{ scope: string; busy: boolean; error: string | null }>({
    scope: identity,
    busy: false,
    error: null,
  })
  const query = useQuery({
    queryKey: key,
    queryFn: ({ signal }) => scenarioEditorApi.resume(scope!, signal),
    enabled: active && !!scope,
    retry: false,
    staleTime: 0,
    // A background focus refresh must not remount an editor with unsaved input.
    refetchOnWindowFocus: false,
  })
  useEffect(
    () => () => {
      operation.current?.abort()
      operation.current = null
    },
    [identity],
  )
  const draft = active && scope && !query.isError ? (query.data ?? undefined) : undefined
  const own = command.scope === identity
  const execute = async (task: (signal: AbortSignal) => Promise<EditorScenario | null>) => {
    if (!active || !scope || operation.current) return false
    const controller = new AbortController()
    operation.current = controller
    setCommand({ scope: identity, busy: true, error: null })
    try {
      const result = await task(controller.signal)
      controller.signal.throwIfAborted()
      if (current.current !== identity) return false
      client.setQueryData(key, result)
      return true
    } catch {
      if (!controller.signal.aborted && current.current === identity)
        setCommand({
          scope: identity,
          busy: false,
          error: '저장하지 못했어요. 현재 입력을 확인하고 다시 시도해 주세요.',
        })
      return false
    } finally {
      if (operation.current === controller) {
        operation.current = null
        setCommand((value) => (value.scope === identity ? { ...value, busy: false } : value))
      }
    }
  }
  return {
    draft,
    loading: active && !!scope && query.isPending,
    busy: own && command.busy,
    error:
      (own && command.error) ||
      (query.isError ? '초안을 불러오지 못했어요. 다시 시도해 주세요.' : null),
    retry: () => {
      setCommand({ scope: identity, busy: false, error: null })
      return query.refetch()
    },
    begin: async () => {
      if (draft) return true
      if (!scope || !twinVersion || query.isPending || query.isError) return false
      if (creation.current?.scope !== identity)
        creation.current = {
          scope: identity,
          key: crypto.randomUUID(),
          body: { name: '내 계획', baseTwinVersion: twinVersion },
        }
      const saved = creation.current
      return execute(async (signal) => {
        const id = await scenarioEditorApi.create(scope, saved.body, saved.key, signal)
        const doc = await scenarioEditorApi.detail(scope, id, signal)
        if (creation.current === saved) creation.current = null
        return doc
      })
    },
    discard: async (confirmed: boolean) => {
      if (!confirmed || !draft || !scope) return false
      return execute(async (signal) => {
        try {
          await scenarioEditorApi.discard(scope, draft.scenarioId, signal, draft.etag)
        } catch (error) {
          if (
            error instanceof ApiError &&
            error.status === 409 &&
            error.body.code === 'VERSION_CONFLICT' &&
            current.current === identity &&
            !signal.aborted
          ) {
            // Re-read the draft; a saved plan in another tab must never be retried as a deletion.
            await query.refetch()
          }
          throw error
        }
        if (current.current === identity) creation.current = null
        return null
      })
    },
    save: async (task: (draft: EditorScenario, signal: AbortSignal) => Promise<unknown>) => {
      if (!draft || !scope) return false
      return execute(async (signal) => {
        await task(draft, signal)
        return scenarioEditorApi.detail(scope, draft.scenarioId, signal)
      })
    },
  }
}
