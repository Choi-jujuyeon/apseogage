import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { z } from 'zod'
import { ApiError, apiFetchResponse } from '@/shared/api'
import type { ReadScope } from '@/features/diagnostic-summary/api'

const savedSchema = z.object({
  scenarioId: z.string(),
  name: z.string(),
  status: z.literal('SAVED'),
  scenarioVersion: z.number().int().positive(),
  snapshotId: z.string().regex(/^snp_[0-9A-HJKMNP-TV-Z]{26}$/),
  resultId: z.string(),
  savedAt: z.iso.datetime({ offset: true }),
})

/** The parent keys this form by user, business, store and result to discard stale UI state. */
export function ResultSaveAction({
  scope,
  scenarioId,
  resultId,
  scenarioVersion,
}: {
  scope: ReadScope
  scenarioId: string
  resultId: string
  scenarioVersion: number
}) {
  const [open, setOpen] = useState(false)
  const [name, setName] = useState('')
  const save = useMutation({
    retry: false,
    mutationFn: async () => {
      const response = await apiFetchResponse<unknown>(
        `/businesses/${encodeURIComponent(scope.businessId)}/stores/${encodeURIComponent(scope.storeId)}/scenarios/${encodeURIComponent(scenarioId)}/save`,
        {
          method: 'POST',
          headers: { 'If-Match': `"${scenarioVersion}"` },
          body: JSON.stringify({ name: name.trim(), resultId }),
        },
      )
      const data = savedSchema.parse(response.data)
      if (
        data.scenarioId !== scenarioId ||
        data.resultId !== resultId ||
        data.scenarioVersion !== scenarioVersion ||
        response.headers.get('ETag') !== `"${scenarioVersion}"`
      )
        throw new Error('Invalid saved result')
      return data
    },
  })
  if (save.isSuccess)
    return (
      <div role="status">
        <p>계획을 저장했어요.</p>
        <a className="rc-action rc-primary" href="/scenarios/saved#saved">
          저장한 계획 보기
        </a>
      </div>
    )
  return (
    <div>
      <button
        className="rc-action rc-primary"
        type="button"
        onClick={() => setOpen(true)}
        disabled={open}
      >
        이 계획 저장
      </button>
      {open && (
        <form
          onSubmit={(event) => {
            event.preventDefault()
            if (name.trim() && name.trim().length <= 40 && !save.isPending) save.mutate()
          }}
        >
          <label>
            계획 이름
            <input
              value={name}
              maxLength={40}
              onChange={(event) => setName(event.target.value)}
              disabled={save.isPending}
            />
          </label>
          <p>계산 당시의 입력과 결과를 저장해요. 목표 선택은 저장한 계획에서 할 수 있어요.</p>
          {save.isError && (
            <p role="alert">
              {save.error instanceof ApiError && save.error.status === 409
                ? '계획이 변경됐어요. 다시 계산한 결과에서 저장해 주세요.'
                : '저장 결과를 확인하지 못했어요. 저장한 계획을 확인한 뒤 다시 시도해 주세요.'}
            </p>
          )}
          <button
            type="submit"
            className="rc-action"
            disabled={
              !name.trim() ||
              save.isPending ||
              (save.error instanceof ApiError && save.error.status === 409)
            }
          >
            {save.isPending ? '저장 중…' : '저장 확인'}
          </button>
          <button
            type="button"
            className="rc-action"
            disabled={save.isPending}
            onClick={() => {
              setOpen(false)
              save.reset()
            }}
          >
            취소
          </button>
        </form>
      )}
    </div>
  )
}
