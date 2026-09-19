import { useRef, useState, type CSSProperties } from 'react'
import { customApplications, customCardInput } from '@/features/scenario-draft/customCardInput'
import type { EditorCard } from '@/features/scenario-draft/scenarioEditorApi'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'

const inputStyle: CSSProperties = {
  boxSizing: 'border-box',
  minWidth: 0,
  padding: '11px 13px',
  border: '1px solid var(--line-strong)',
  background: 'var(--white)',
  color: 'var(--text-title)',
  font: 'var(--fw-regular) var(--fs-sm)/1.4 var(--font-ui)',
}

export function CustomCardForm({
  busy,
  onCreate,
  onAdded,
}: {
  busy: boolean
  onCreate: (body: ReturnType<typeof customCardInput>, key: string) => Promise<EditorCard | null>
  onAdded: (card: EditorCard) => void
}) {
  const [name, setName] = useState('')
  const [amount, setAmount] = useState('')
  const [application, setApplication] = useState('')
  const [error, setError] = useState<string | null>(null)
  const pending = useRef(false)
  const request = useRef<{ fingerprint: string; key: string } | null>(null)
  const Button = prototypeWindow.DS.Button
  return (
    <form
      onSubmit={async (event) => {
        event.preventDefault()
        if (busy || pending.current) return
        setError(null)
        try {
          const body = customCardInput(name, amount, application)
          const fingerprint = JSON.stringify(body)
          if (request.current?.fingerprint !== fingerprint)
            request.current = { fingerprint, key: crypto.randomUUID() }
          pending.current = true
          const card = await onCreate(body, request.current.key)
          if (!card) {
            setError('저장하지 못했어요. 입력을 유지했으니 다시 시도해 주세요.')
            return
          }
          onAdded(card)
          request.current = null
          setName('')
          setAmount('')
          setApplication('')
        } catch (error) {
          setError(error instanceof Error ? error.message : '입력을 확인해 주세요.')
        } finally {
          pending.current = false
        }
      }}
    >
      <fieldset
        disabled={busy}
        style={{
          border: 0,
          padding: 0,
          margin: 0,
          display: 'flex',
          flexDirection: 'column',
          gap: 12,
        }}
      >
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <input
            aria-label="카드 이름"
            maxLength={100}
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="무엇을 하실 건가요? (예: 커피 트럭 운영)"
            style={{ ...inputStyle, flex: 1 }}
          />
          <Button variant="primary" size="lg" type="submit" disabled={busy || !name.trim()}>
            카드 만들기
          </Button>
        </div>
        <div
          style={{
            display: 'flex',
            gap: 8,
            flexWrap: 'wrap',
            font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)',
          }}
        >
          <label>
            적용 방식{' '}
            <select
              style={inputStyle}
              value={application}
              onChange={(e) => setApplication(e.target.value)}
            >
              <option value="">선택해 주세요</option>
              {Object.entries(customApplications).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <label>
            직접 카드 금액 (만원){' '}
            <input
              inputMode="decimal"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              style={{ ...inputStyle, width: 100 }}
            />
          </label>
        </div>
        <span
          style={{
            font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)',
            color: 'var(--text-muted)',
          }}
        >
          입력한 금액으로 초안에 저장해요. 실행 월과 기간은 다음 단계에서, 추가 효과는 배치 화면에서
          확인해 주세요.
        </span>
        {error && <span role="alert">{error}</span>}
      </fieldset>
    </form>
  )
}
