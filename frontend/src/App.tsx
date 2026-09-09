import { Link, Navigate, Route, Routes } from 'react-router-dom'
import { ScreenStub } from './pages/ScreenStub'
import { SCREEN_ROUTES } from './pages/routes'
import { DashboardPreview } from './features/dashboard/DashboardPreview'
import { ComparisonPreview } from './features/result-comparison/ComparisonPreview'

export default function App() {
  return (
    <Routes>
      <Route path="/" element={<Navigate to="/dashboard" replace />} />
      <Route path="/dashboard" element={<DashboardPreview />} />
      <Route path="/scenarios/result" element={<ComparisonPreview />} />
      <Route path="*" element={<SkeletonScreens />} />
    </Routes>
  )
}

function SkeletonScreens() {
  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white px-6 py-3">
        <span className="text-sm font-semibold">앞서가게</span>
        <span className="ml-2 text-xs text-slate-500">Phase 1 Skeleton</span>
      </header>

      <nav className="border-b border-slate-200 bg-white px-6 py-2">
        <ul className="flex flex-wrap gap-x-3 gap-y-1 text-xs">
          {SCREEN_ROUTES.map((s) => (
            <li key={s.id}>
              <Link className="text-sky-700 hover:underline" to={s.path.replace(':alertId', '1')}>
                {s.id}
              </Link>
            </li>
          ))}
        </ul>
      </nav>

      <main>
        <Routes>
          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          {SCREEN_ROUTES.filter((s) => !['/dashboard', '/scenarios/result'].includes(s.path)).map(
            (s) => (
              <Route key={s.id} path={s.path} element={<ScreenStub screen={s} />} />
            ),
          )}
        </Routes>
      </main>
    </div>
  )
}
