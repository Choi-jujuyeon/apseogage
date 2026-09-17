import { useSession } from '@/features/auth/session'
import { twinScopeKey, validVersion, type TwinScope } from './model'

// Only scoped public version identifiers; no financial response is stored here.
const selectedVersions = new Map<string, number>()
useSession.subscribe((state, previous) => {
  if (state.user?.userId !== previous.user?.userId) selectedVersions.clear()
})

export function versionCursor(scope: TwinScope, version?: number): number | undefined {
  const key = `apseogage:twin-version:v1:${twinScopeKey(scope)}`
  if (validVersion(version)) selectedVersions.set(key, version)
  try {
    if (validVersion(version)) sessionStorage.setItem(key, String(version))
    const stored = Number(sessionStorage.getItem(key))
    return selectedVersions.get(key) ?? (validVersion(stored) ? stored : undefined)
  } catch {
    // Restored Jobs remain readable at their exact version even if storage is denied.
    return selectedVersions.get(key)
  }
}
