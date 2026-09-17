import { z } from 'zod'
const previewSchema = z.object({
  resultKind: z.literal('PREVIEW'),
  previewStatus: z.literal('READY'),
  inputVersion: z.number().int(),
  scenarioVersion: z.number().int(),
  twinVersion: z.number().int(),
  goalEvaluation: z
    .object({
      monthly: z
        .array(z.object({ month: z.string(), targetBalance: z.number().int().safe() }))
        .length(12),
      limitations: z.array(z.string()).default([]),
    })
    .nullish(),
  monthly: z
    .array(
      z.object({
        month: z.string().regex(/^\d{4}-(0[1-9]|1[0-2])$/),
        endingBalance: z.number().int().safe(),
        netCashFlow: z.number().int().safe(),
      }),
    )
    .length(12),
})
export function checkedEditorPreview(raw: unknown, scenarioVersion: number, twinVersion: number) {
  const result = previewSchema.parse(raw)
  if (
    result.inputVersion !== scenarioVersion ||
    result.scenarioVersion !== scenarioVersion ||
    result.twinVersion !== twinVersion
  )
    throw Error('미리보기 기준이 달라요.')
  const indices = result.monthly.map(
    ({ month }) => Number(month.slice(0, 4)) * 12 + Number(month.slice(5)),
  )
  if (indices.some((value, index) => index > 0 && value !== indices[index - 1]! + 1))
    throw Error('미리보기 월 순서가 올바르지 않아요.')
  if (
    result.goalEvaluation &&
    result.goalEvaluation.monthly.some((row, index) => row.month !== result.monthly[index]?.month)
  )
    throw Error('목표 금액의 월 기준이 달라요.')
  return result
}
