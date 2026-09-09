import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { DashboardContent } from './DashboardContent'
import { validateDashboard } from './model'
import type { DashboardLoader, DashboardSnapshot } from './model'
import { SimulationShell } from '../simulation/SimulationShell'

type Props = { businessId: string; storeId: string; load: DashboardLoader }
type LoadState = {
  key: string
  load: DashboardLoader
  attempt: number
  status: 'loading' | 'error' | 'ready'
  data: DashboardSnapshot | null
}

export function DashboardPage({ businessId, storeId, load }: Props) {
  const key = JSON.stringify([businessId, storeId])
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState<LoadState>({
    key,
    load,
    attempt,
    status: 'loading',
    data: null,
  })
  useEffect(() => {
    const controller = new AbortController()
    Promise.resolve()
      .then(() => load({ businessId, storeId, signal: controller.signal }))
      .then((data) => {
        if (controller.signal.aborted) return
        if (data) validateDashboard(data, businessId, storeId)
        setState({ key, load, attempt, status: 'ready', data })
      })
      .catch(() => {
        if (!controller.signal.aborted)
          setState({ key, load, attempt, status: 'error', data: null })
      })
    return () => controller.abort()
  }, [key, businessId, storeId, load, attempt])
  // Do not display stale data even on the render before the new effect runs.
  const current =
    state.key === key && state.load === load && state.attempt === attempt
      ? state
      : { ...state, status: 'loading', data: null }
  const data = current.data
  return (
    <SimulationShell storeName={data?.storeName} active="dashboard" mainId="dashboard-main">
      {current.status === 'loading' ? (
        <div className="df-state" role="status">
          <span className="df-loader" aria-hidden="true" />
          <h1>가게의 흐름을 불러오고 있어요</h1>
          <p>계산 결과와 기준 시점을 함께 가져옵니다.</p>
        </div>
      ) : current.status === 'error' ? (
        <div className="df-state" role="alert">
          <span className="df-state-icon" aria-hidden="true">
            !
          </span>
          <h1>대시보드를 불러오지 못했어요</h1>
          <p>데이터가 연결되지 않았거나 결과를 확인할 수 없어요.</p>
          <button
            className="df-button df-primary"
            type="button"
            onClick={() => setAttempt((v) => v + 1)}
          >
            다시 불러오기
          </button>
        </div>
      ) : !data ? (
        <div className="df-state">
          <span className="df-state-icon" aria-hidden="true">
            ↗
          </span>
          <h1>아직 표시할 결과가 없어요</h1>
          <p>
            가게 데이터를 연결하고 최초 분석을 완료하면
            <br />
            현재 흐름을 바탕으로 기본 예상을 볼 수 있어요.
          </p>
          <Link className="df-button df-primary" to="/connections">
            데이터 연결하기
          </Link>
        </div>
      ) : (
        <DashboardContent
          key={`${data.businessId}/${data.storeId}/${data.result.id}/${data.result.version}`}
          data={data}
        />
      )}
    </SimulationShell>
  )
}
