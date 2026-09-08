import type { ScreenRoute } from '@/shared/config'
import styles from './ScreenStubPage.module.css'

/** Phase 1 자리표시자. 라우팅이 동작하는지만 확인한다. */
export function ScreenStubPage({ screen }: { screen: ScreenRoute }) {
  return (
    <section className={styles.container}>
      <p className={styles.screenId}>{screen.id}</p>
      <h1 className={styles.title}>{screen.title}</h1>
      <p className={styles.description}>이 화면은 이후 Phase 에서 구현합니다.</p>
    </section>
  )
}
