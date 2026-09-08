import { Link, Outlet } from 'react-router-dom'
import { SCREEN_ROUTES } from '@/shared/config'
import styles from './AppShell.module.css'

/** 실제 화면 이관 전까지 공통 헤더와 화면 탐색을 제공하는 앱 셸이다. */
export function AppShell() {
  return (
    <div className={styles.shell}>
      <header className={styles.header}>
        <span className={styles.brand}>앞서가게</span>
        <span className={styles.phase}>Phase 1 Skeleton</span>
      </header>

      <nav className={styles.navigation} aria-label="개발 화면 탐색">
        <ul className={styles.navigationList}>
          {SCREEN_ROUTES.map((screen) => (
            <li key={screen.id}>
              <Link className={styles.navigationLink} to={screen.path.replace(':alertId', '1')}>
                {screen.id}
              </Link>
            </li>
          ))}
        </ul>
      </nav>

      <main className={styles.main}>
        <Outlet />
      </main>
    </div>
  )
}
