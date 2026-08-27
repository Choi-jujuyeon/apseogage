import type { ScreenRoute } from './routes'

/** Phase 1 자리표시자. 라우팅이 동작하는지만 확인한다. */
export function ScreenStub({ screen }: { screen: ScreenRoute }) {
  return (
    <section className="p-6">
      <p className="text-xs font-mono text-slate-500">{screen.id}</p>
      <h1 className="mt-1 text-xl font-semibold text-slate-900">{screen.title}</h1>
      <p className="mt-4 text-sm text-slate-600">이 화면은 이후 Phase 에서 구현합니다.</p>
    </section>
  )
}
