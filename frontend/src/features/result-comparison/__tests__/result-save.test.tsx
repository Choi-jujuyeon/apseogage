import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, it, vi } from 'vitest'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ResultSaveAction } from '../ResultSaveAction'

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})
const props = {
  scope: { businessId: 'biz_one', storeId: 'str_one' },
  scenarioId: 'scn_01JAV8Q3M7XKPZ9WY2RTBCDEFG',
  resultId: 'res_01JAV8Q3M7XKPZ9WY2RTBCDEFG',
  scenarioVersion: 7,
}
function mount() {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <ResultSaveAction {...props} />
    </QueryClientProvider>,
  )
}
it('saves the calculated version and only announces a validated persisted snapshot', async () => {
  const fetch = vi
    .fn()
    .mockResolvedValue(
      new Response(
        JSON.stringify({
          scenarioId: props.scenarioId,
          name: '가을 계획',
          status: 'SAVED',
          scenarioVersion: 7,
          snapshotId: 'snp_01JAV8Q3M7XKPZ9WY2RTBCDEFG',
          resultId: props.resultId,
          savedAt: '2026-09-17T00:00:00Z',
        }),
        { status: 200, headers: { ETag: '"7"' } },
      ),
    )
  vi.stubGlobal('fetch', fetch)
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '이 계획 저장' }))
  await user.type(screen.getByLabelText('계획 이름'), '가을 계획')
  await user.click(screen.getByRole('button', { name: '저장 확인' }))
  expect(await screen.findByText('계획을 저장했어요.')).toBeInTheDocument()
  expect(fetch).toHaveBeenCalledTimes(1)
  expect(fetch.mock.calls[0]![0]).toContain(`/scenarios/${props.scenarioId}/save`)
  expect(new Headers(fetch.mock.calls[0]![1].headers).get('If-Match')).toBe('"7"')
  expect(JSON.parse(fetch.mock.calls[0]![1].body)).toEqual({
    name: '가을 계획',
    resultId: props.resultId,
  })
})
it('preserves input and does not retry a version conflict automatically', async () => {
  const fetch = vi
    .fn()
    .mockResolvedValue(
      new Response(
        JSON.stringify({ code: 'VERSION_CONFLICT', message: 'conflict', requestId: 'test' }),
        { status: 409 },
      ),
    )
  vi.stubGlobal('fetch', fetch)
  mount()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '이 계획 저장' }))
  await user.type(screen.getByLabelText('계획 이름'), '내 계획')
  await user.click(screen.getByRole('button', { name: '저장 확인' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('계획이 변경됐어요')
  expect(screen.getByLabelText('계획 이름')).toHaveValue('내 계획')
  expect(fetch).toHaveBeenCalledTimes(1)
})

it.each(['eval_01JAV8Q3M7XKPZ9WY2RTBCDEFG', null])('rejects a missing or substituted snapshot identity (%s)', async (snapshotId) => {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ scenarioId: props.scenarioId, name: '계획', status: 'SAVED', scenarioVersion: 7, snapshotId, resultId: props.resultId, savedAt: '2026-09-17T00:00:00Z' }), { status: 200, headers: { ETag: '"7"' } })))
  mount(); const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: '이 계획 저장' }))
  await user.type(screen.getByLabelText('계획 이름'), '계획')
  await user.click(screen.getByRole('button', { name: '저장 확인' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('저장 결과를 확인하지 못했어요')
  expect(screen.queryByText('계획을 저장했어요.')).not.toBeInTheDocument()
})
