import { useEffect, useMemo, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { PrototypeDialog, PrototypeDialogTitle } from '@/shared/ui/PrototypeDialog'
import { ApiError } from '@/shared/api'
import {
  createDraft,
  draftPayload,
  proposeAssumptions,
  type ReceiptDraft,
} from './assumptions'
import { stringifyExact } from './decimal'
import { twinApi } from './api'
import { clearVersionCursor } from './selection'
import { settlementApi } from '@/features/settlement-review/api'
import { money, type Baseline, type Twin, type TwinScope } from './model'
import {
  Confirmation,
  CostFields,
  Field,
  Group,
  PaymentFields,
  ReceiptFields,
} from './AssumptionFields'
import styles from './twin.module.css'

/** 같은 정산 조건인가. id 는 행마다 새로 만들므로 값만 본다. */
function sameTerms(current: ReceiptDraft[], proposed: ReceiptDraft[]): boolean {
  const key = (rows: ReceiptDraft[]) =>
    rows.map((r) => `${r.share}|${r.delayDays}|${r.feeRate}`).join(',')
  return key(current) === key(proposed)
}

export function TwinAssumptionsDialog({
  scope,
  twin,
  baseline,
  onClose,
  onSaved,
}: {
  scope: TwinScope
  twin: Twin
  baseline: Baseline
  onClose: () => void
  onSaved: (version: number) => void
}) {
  /**
   * 시스템이 이미 관측·확정한 값을 후보로 채운다 (Spec 2026-09-22 §A).
   *
   * 반복 지출은 Twin 응답에 함께 오므로 첫 렌더부터 채워진다. 정산 조건은 REC-01 을 따로
   * 읽어야 해서 조금 늦게 온다 — 조회가 실패하거나 비어도 폼은 그대로 열린다. 가정 확인이
   * 정산 조회에 의존하면 그 장애가 시뮬레이션 진입을 막는다.
   */
  const client = useQueryClient()
  const settlements = useQuery({
    queryKey: ['assumption-settlement-evidence', scope.businessId, scope.storeId],
    queryFn: ({ signal }) => settlementApi.settlements(scope, {}, signal),
    staleTime: 60_000,
    retry: false,
  })
  const proposal = useMemo(
    () =>
      proposeAssumptions(twin.baseDate!, {
        recurringOutflows: twin.recurringOutflows,
        settlements: settlements.data?.content,
      }),
    [twin.baseDate, twin.recurringOutflows, settlements.data],
  )
  const [draft, setDraft] = useState(() =>
    createDraft(twin.baseDate!, twin.assumptions, proposal),
  )
  /**
   * 늦게 온 정산 제안을 한 번만 채운다.
   *
   * 저장된 가정이 있거나 사용자가 이미 채널을 넣었으면 건드리지 않는다 — 고친 값을 덮으면
   * 안 된다. 그 경우에는 칸 옆의 `시스템 추정 … [적용]` 이 담당한다.
   */
  const filled = useRef(false)
  useEffect(() => {
    if (filled.current || twin.assumptions || proposal.receipts.length === 0) return
    filled.current = true
    setDraft((current) =>
      current.receipts.length > 0 ? current : { ...current, receipts: proposal.receipts },
    )
  }, [proposal, twin.assumptions])
  const frozenEvidence = baseline.forecastBasis?.heldCardEvidence ?? []
  const [confirmed, setConfirmed] = useState(false)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<string>()
  const alive = useRef(true)
  const inFlight = useRef(false)
  const attempt = useRef<{ body: string; key: string; version: number }>()
  useEffect(() => {
    alive.current = true
    return () => {
      alive.current = false
    }
  }, [])
  const submit = async (event: React.FormEvent) => {
    event.preventDefault()
    if (inFlight.current || !confirmed) return
    setError(undefined)
    try {
      const body = stringifyExact(draftPayload(draft))
      if (attempt.current?.body !== body)
        attempt.current = { body, key: crypto.randomUUID(), version: twin.twinVersion! }
      const request = attempt.current!
      inFlight.current = true
      setPending(true)
      const saved = await twinApi.saveAssumptions(scope, request.version, request.key, request.body)
      if (alive.current) onSaved(saved.twinVersion)
    } catch (e) {
      if (!alive.current) return
      // 409 의 원인은 둘이다 (`api-spec/endpoints/twin.md:680`) —
      // `VERSION_CONFLICT`(기준 버전이 낡음) 와 `IDEMPOTENCY_KEY_REUSED`(같은 키·다른 요청).
      // 고정을 놓는 것은 앞쪽뿐이다. 뒤쪽까지 놓으면 같은 입력의 멱등 재시도가 깨진다.
      if (e instanceof ApiError && e.status === 409 && e.body.code === 'VERSION_CONFLICT') {
        /**
         * `If-Match` 가 어긋났다 = 들고 있던 기준 버전이 낡았다
         * (`api-spec/endpoints/twin.md:715` — 조용히 덮어쓰지 않는다).
         *
         * 낡은 고정을 놓고 최신을 다시 읽는다. 예전에는 여기서 "최신 버전을 확인한 뒤
         * 다시 검토해 주세요" 라고만 안내했는데, **확인할 방법을 주지 않았다** — 2026-09-22
         * 운영에서 사장님이 개발자도구로 고정 키를 손으로 지워야 했다.
         *
         * **자동으로 다시 저장하지 않는다.** 낡은 기준에서 만든 값을 새 기준에 그대로 밀어
         * 넣으면 사용자가 보지 못한 변화를 승인하게 된다. 입력은 남기고 한 번 더 누르게 한다.
         */
        clearVersionCursor(scope)
        // 기준 버전이 달라졌으므로 같은 요청이 아니다. 멱등성 키를 재사용하지 않는다.
        attempt.current = undefined
        void client.invalidateQueries({
          queryKey: ['twin', scope.userId, scope.businessId, scope.storeId],
        })
        setError('최신 기준으로 다시 불러왔어요. 입력은 그대로예요. 내용을 확인한 뒤 다시 저장해 주세요.')
        return
      }
      setError(
        e instanceof ApiError && e.status === 409
          ? '다른 버전과 충돌했어요. 입력은 유지돼요. 최신 버전을 확인한 뒤 내용을 다시 검토해 주세요.'
          : e instanceof Error
            ? e.message
            : '저장 결과를 확인하지 못했어요. 같은 입력으로 다시 시도해 주세요.',
      )
    } finally {
      inFlight.current = false
      if (alive.current) setPending(false)
    }
  }
  const groups = [
    {
      id: 'costs',
      title: '운영 비용과 지급 조건',
      missing: draft.confirmations.operatingCosts === 'UNKNOWN',
      content: (
        <>
          <Confirmation
            name="operatingCosts"
            label="운영 비용 확인"
            draft={draft}
            onChange={setDraft}
          />
          {draft.costs.map((c, i) => (
            <CostFields
              key={c.id}
              cost={c}
              twin={twin}
              update={(next) =>
                setDraft({ ...draft, costs: draft.costs.map((c, k) => (k === i ? next : c)) })
              }
              remove={() => setDraft({ ...draft, costs: draft.costs.filter((_, k) => k !== i) })}
            />
          ))}
          <button
            type="button"
            className={styles.retry}
            onClick={() =>
              setDraft({
                ...draft,
                costs: [
                  ...draft.costs,
                  {
                    id: crypto.randomUUID(),
                    category: 'OPERATING_COST',
                    driver: 'FIXED',
                    amount: '',
                    rate: '',
                    effectiveFrom: draft.effectiveFrom,
                    effectiveTo: draft.effectiveTo,
                    paymentDay: '',
                    paymentMonthOffset: '',
                    currentMonthPayment: 'UNKNOWN',
                    cashTreatment: 'SEPARATE_PAYMENT',
                    replacesRecurringPatternId: null,
                  },
                ],
              })
            }
          >
            운영 비용 추가
          </button>
        </>
      ),
    },
    {
      id: 'receipts',
      title: '매출 정산과 입금 조건',
      missing: draft.confirmations.receipts === 'UNKNOWN',
      content: (
        <>
          <p className={styles.note}>
            비중 합계는 100%예요. 지연일은 달력일 기준이며 영업일 계산이 아니에요.
          </p>
          <Confirmation name="receipts" label="정산 조건 확인" draft={draft} onChange={setDraft} />
          {/* 저장된 값이 시스템 추정과 다르면 함께 보여준다. 2026-09-22 운영에는 실제 2.5%·2일
              대신 0%·0일이 저장돼 있었다 — 폼이 빈칸으로 열려 관문을 통과시키려고 넣은 값이다.
              출처를 글로 밝힌다 (FR-TWIN-011). 누르지 않으면 아무것도 바뀌지 않는다. */}
          {proposal.receipts.length > 0 && !sameTerms(draft.receipts, proposal.receipts) && (
            <p className={styles.note}>
              시스템 추정:{' '}
              {proposal.receipts
                .map((r) => `비중 ${r.share}% · 수수료 ${r.feeRate}% · 입금 ${r.delayDays}일`)
                .join(' / ')}{' '}
              (관측된 정산 {settlements.data?.content.length ?? 0}건에서 계산){' '}
              <button
                type="button"
                className={styles.retry}
                onClick={() => setDraft({ ...draft, receipts: proposal.receipts })}
              >
                이 값으로 채우기
              </button>
            </p>
          )}
          {draft.receipts.map((r, i) => (
            <ReceiptFields
              key={r.id}
              receipt={r}
              update={(next) =>
                setDraft({ ...draft, receipts: draft.receipts.map((r, k) => (k === i ? next : r)) })
              }
              remove={() =>
                setDraft({ ...draft, receipts: draft.receipts.filter((_, k) => k !== i) })
              }
            />
          ))}
          <button
            type="button"
            className={styles.retry}
            onClick={() =>
              setDraft({
                ...draft,
                receipts: [
                  ...draft.receipts,
                  { id: crypto.randomUUID(), share: '', delayDays: '', feeRate: '' },
                ],
              })
            }
          >
            정산 채널 추가
          </button>
        </>
      ),
    },
    {
      id: 'payments',
      title: '대출·세금·기타 지급',
      missing: ['debtPayments', 'taxPayments', 'otherPayments'].some(
        (k) => draft.confirmations[k as 'debtPayments'] === 'UNKNOWN',
      ),
      content: (
        <>
          <Confirmation
            name="debtPayments"
            label="대출 지급 확인"
            draft={draft}
            onChange={setDraft}
          />
          <Confirmation
            name="taxPayments"
            label="세금 지급 확인"
            draft={draft}
            onChange={setDraft}
          />
          <Confirmation
            name="otherPayments"
            label="기타 지급 확인"
            draft={draft}
            onChange={setDraft}
          />
          {draft.payments.map((p, i) => (
            <PaymentFields
              key={p.id}
              payment={p}
              twin={twin}
              evidence={frozenEvidence}
              costs={draft.costs}
              update={(next) =>
                setDraft({ ...draft, payments: draft.payments.map((p, k) => (k === i ? next : p)) })
              }
              remove={() =>
                setDraft({ ...draft, payments: draft.payments.filter((_, k) => k !== i) })
              }
            />
          ))}
          <button
            type="button"
            className={styles.retry}
            onClick={() =>
              setDraft({
                ...draft,
                payments: [
                  ...draft.payments,
                  {
                    id: crypto.randomUUID(),
                    category: 'OTHER',
                    amount: '',
                    dueDate: '',
                    state: 'UNKNOWN',
                  },
                ],
              })
            }
          >
            지급 일정 추가
          </button>
          <Field
            label="세금 준비금 (원)"
            value={draft.taxReserve}
            onChange={(taxReserve) => setDraft({ ...draft, taxReserve })}
          />
          <p className={styles.note}>준비금은 지급 일정과 별개예요. 빈 값은 미확인으로 보존해요.</p>
        </>
      ),
    },
    {
      id: 'cash',
      title: '현금 범위와 대사 확인',
      missing:
        draft.confirmations.cashScope === 'UNKNOWN' ||
        draft.confirmations.reconciliation === 'UNKNOWN',
      content: (
        <>
          <Confirmation
            name="cashScope"
            label="현금 범위 확인"
            draft={draft}
            onChange={setDraft}
            allowNone={false}
          />
          <Confirmation
            name="reconciliation"
            label="실제·예정 중복 대사 확인"
            draft={draft}
            onChange={setDraft}
            allowNone={false}
          />
          <p className={styles.note}>
            확인만으로 실제 관측 자료가 완전해지지는 않아요. 기존 예정과 생성 비용이 겹치면 계산이
            제한될 수 있어요.
          </p>
        </>
      ),
    },
    {
      id: 'revenue',
      title: '매출 전망과 기간',
      missing: draft.remainingRevenue === '' || !draft.partial,
      content: (
        <>
          <div className={styles.formGrid}>
            <Field
              label="가정 시작일"
              type="date"
              value={draft.effectiveFrom}
              onChange={(effectiveFrom) => setDraft({ ...draft, effectiveFrom })}
            />
            <Field
              label="가정 종료일"
              type="date"
              value={draft.effectiveTo}
              onChange={(effectiveTo) => setDraft({ ...draft, effectiveTo })}
            />
          </div>
          <Field
            label="월 매출 성장률 (%)"
            value={draft.growth}
            onChange={(growth) => setDraft({ ...draft, growth })}
          />
          <p className={styles.note}>
            비워 두면 시스템 전망을 유지해요. 0은 매월 성장 없음이에요. 비율은 소수점 이하
            36자리까지 입력할 수 있어요.
          </p>
          <label>
            <input
              type="checkbox"
              checked={draft.partial}
              onChange={(e) => setDraft({ ...draft, partial: e.target.checked })}
            />
            불완전한 POS 과거 자료를 매출 전망에 사용하는 데 동의해요
          </label>
          <Field
            label="당일 남은 매출 (원)"
            value={draft.remainingRevenue}
            onChange={(remainingRevenue) => setDraft({ ...draft, remainingRevenue })}
          />
          <p className={styles.note}>
            {draft.currentDayDate} (Asia/Seoul) 관측 매출에 추가될 잔여분이에요. 0도 직접 확인해
            주세요.
          </p>
          <Field
            label="확인한 휴무일 (쉼표로 구분)"
            value={draft.closedDates}
            onChange={(closedDates) => setDraft({ ...draft, closedDates })}
          />
          <details>
            <summary>월별 계절 배수</summary>
            <div className={styles.formGrid}>
              {Array.from({ length: 12 }, (_, i) => String(i + 1)).map((m) => (
                <Field
                  key={m}
                  label={`${m}월 계절 배수`}
                  value={draft.seasonality[m] ?? ''}
                  onChange={(v) =>
                    setDraft({ ...draft, seasonality: { ...draft.seasonality, [m]: v } })
                  }
                />
              ))}
            </div>
          </details>
        </>
      ),
    },
  ].sort((a, b) => Number(b.missing) - Number(a.missing))
  return (
    <PrototypeDialog
      label="기본 예상 가정 확인"
      onClose={onClose}
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 1000,
        background: 'rgba(20,25,24,.4)',
        display: 'grid',
        placeItems: 'center',
        padding: 16,
      }}
    >
      <form className={styles.assumptionsDialog} onSubmit={submit}>
        <div className={styles.dialogHeader}>
          <PrototypeDialogTitle className={styles.heading}>
            기본 예상 가정 확인
          </PrototypeDialogTitle>
          <button type="button" className={styles.retry} onClick={onClose}>
            닫기
          </button>
        </div>
        <p className={styles.note}>
          시스템 전망: {baseline.forecastBasis?.model ?? '자료 부족'} · 기준 {twin.baseDate} · Twin {twin.twinVersion}
          {baseline.forecastBasis?.dataProvenance?.testDataBased ? ' · 테스트 자료 기반' : baseline.forecastBasis?.dataProvenance?.kinds?.includes('UNKNOWN') ? ' · 출처 미확인 자료' : ''}
        </p>
        <p className={styles.note}>
          관측 자료가 일부만 포함될 수 있어요. 사용자 확인은 관측 완전성을 증명하지 않아요.
        </p>
        <p className={styles.note}>
          서버가 확인한 최소 유지 잔액: {money(baseline.minimumReserveAmount)} ·{' '}
          <a href="#mypage">설정에서 확인</a>
        </p>
        <fieldset disabled={pending} className={styles.formBody}>
          {groups.map((g) => (
            <Group key={g.id} title={g.title} missing={g.missing}>
              {g.content}
            </Group>
          ))}
        </fieldset>
        {error && (
          <p role="alert" className={styles.note}>
            {error}
          </p>
        )}
        <label>
          <input
            type="checkbox"
            checked={confirmed}
            disabled={pending}
            onChange={(e) => setConfirmed(e.target.checked)}
          />
          입력한 가정을 확인했어요
        </label>
        <button className={styles.button} disabled={!confirmed || pending}>
          {pending ? '저장 중…' : '확인하고 저장'}
        </button>
        <p className={styles.note}>
          저장 후 새 버전으로 계산해요. 기존 계획은 자동으로 변경하지 않아요.
        </p>
      </form>
    </PrototypeDialog>
  )
}
