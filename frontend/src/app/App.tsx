import { useEffect, useState } from 'react'
import { Route, Routes } from 'react-router-dom'
import { DashboardPreview } from '@/features/dashboard/DashboardPreview'
import { PrototypeV7App } from './prototype'

const prototypeViewsByPath = {
  '/diagnosis': 'first',
  '/ai/chat': 'aichat',
  '/alerts': 'first-anomaly',
  '/me': 'mypage',
  '/connections': 'connect',
  '/scenarios/editor': 'sim-intro',
  '/scenarios/result': 'sim-result',
  '/scenarios/saved': 'saved',
} as const

export function App() {
  const hash = useBrowserHash()

  if (hash === '#dash-plan') {
    return <DashboardPreview />
  }

  return (
    <Routes>
      <Route path="/dashboard" element={<DashboardPreview />} />
      {Object.entries(prototypeViewsByPath).map(([path, view]) => (
        <Route key={path} path={path} element={<PrototypeScreen view={view} />} />
      ))}
      <Route path="*" element={<PrototypeV7App />} />
    </Routes>
  )
}

interface PrototypeScreenProps {
  view: (typeof prototypeViewsByPath)[keyof typeof prototypeViewsByPath]
}

function PrototypeScreen({ view }: PrototypeScreenProps) {
  const hash = `#${view}`

  if (window.location.hash !== hash) {
    window.history.replaceState(null, '', `${window.location.pathname}${window.location.search}${hash}`)
  }

  return <PrototypeV7App key={view} />
}

function useBrowserHash() {
  const [hash, setHash] = useState(() => window.location.hash)

  useEffect(() => {
    const syncHash = () => setHash(window.location.hash)
    const originalPushState = window.history.pushState
    const originalReplaceState = window.history.replaceState

    window.history.pushState = function (...args) {
      originalPushState.apply(this, args)
      syncHash()
    }
    window.history.replaceState = function (...args) {
      originalReplaceState.apply(this, args)
      syncHash()
    }
    window.addEventListener('hashchange', syncHash)
    window.addEventListener('popstate', syncHash)

    return () => {
      window.history.pushState = originalPushState
      window.history.replaceState = originalReplaceState
      window.removeEventListener('hashchange', syncHash)
      window.removeEventListener('popstate', syncHash)
    }
  }, [])

  return hash
}
