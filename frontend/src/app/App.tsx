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
