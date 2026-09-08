import { Navigate, Route, Routes } from 'react-router-dom'
import { ScreenStubPage } from '@/pages/screen-stub'
import { SCREEN_ROUTES } from '@/shared/config'
import { AppShell } from '@/widgets/app-shell'

/** 앱 전역의 URL 구성은 이 파일 한 곳에서 조합한다. */
export function AppRouter() {
  return (
    <Routes>
      <Route element={<AppShell />}>
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        {SCREEN_ROUTES.map((screen) => (
          <Route
            key={screen.id}
            path={screen.path}
            element={<ScreenStubPage screen={screen} />}
          />
        ))}
      </Route>
    </Routes>
  )
}
