import { Route, Routes } from 'react-router-dom'
import { DashboardPreview } from '@/features/dashboard/DashboardPreview'
import { useSessionRestore } from '@/features/auth'
import { readMonthCursor } from '@/features/twin/monthSelection'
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
  // 저장된 세션을 되살리는 동안은 아무 화면도 그리지 않는다. 먼저 그리면 보호 API 가 401 을
  // 맞고 로그인 화면으로 튀었다가 복원 완료 후 되돌아온다. 저장분이 없으면 즉시 끝난다.
  const { restoring } = useSessionRestore()
  if (restoring) return null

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
  const hash =
    view === 'first' && readMonthCursor(window.location.hash) ? window.location.hash : `#${view}`

  if (window.location.hash !== hash) {
    window.history.replaceState(
      null,
      '',
      `${window.location.pathname}${window.location.search}${hash}`,
    )
  }

  return <PrototypeV7App key={view} />
}
