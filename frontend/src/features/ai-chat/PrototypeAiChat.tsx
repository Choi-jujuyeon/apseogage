import { useEffect, useRef, useState, type CSSProperties, type ReactNode } from 'react'
import { DS, prototypeWindow } from '@/shared/lib/prototype-runtime'
import type { ChatAnswer, ChatContext } from './api'
import { useAiChat } from './useAiChat'

const small: CSSProperties = {
  font: 'var(--fw-regular) 11px/1.6 var(--font-ui)',
  color: 'var(--text-muted)',
}
const body: CSSProperties = {
  font: 'var(--fw-regular) var(--fs-sm)/1.8 var(--font-ui)',
  color: 'var(--text-body)',
  textWrap: 'pretty',
}
const textButton: CSSProperties = {
  cursor: 'pointer',
  border: '1px solid var(--line-strong)',
  background: 'var(--white)',
  padding: '7px 10px',
  color: 'var(--text-title)',
  font: 'var(--fw-bold) var(--fs-xs)/1.4 var(--font-ui)',
}
const externalNotice =
  '외부 상권 출처의 제공 기관·지역·기간을 확인하는 연결이 준비되지 않아 사용할 수 없습니다.'
const planNotice = '저장 계획을 선택하는 연결이 준비되지 않았습니다.'
const warningMessages: Record<string, string> = {
  NO_DATA_AVAILABLE: '질문에 필요한 자료 일부가 없습니다.',
  DATA_SOURCE_DISCONNECTED: '자료 연결이 끊어져 일부 근거를 사용할 수 없습니다.',
  DATA_STALE: '오래된 자료가 포함되어 있습니다. 기준 기간을 확인해 주세요.',
  EXTERNAL_PROVIDER_UNAVAILABLE: '외부 자료 제공 기관에 연결할 수 없습니다.',
}

function dateTime(value: string | undefined) {
  if (!value || !Number.isFinite(Date.parse(value))) return '제공되지 않음'
  return new Intl.DateTimeFormat('ko-KR', {
    dateStyle: 'short',
    timeStyle: 'short',
    timeZone: 'Asia/Seoul',
  }).format(new Date(value))
}
function metricValue(metric: ChatAnswer['metrics'][number]) {
  if (!Number.isFinite(metric.value)) return '제공되지 않음'
  const units = { KRW: '원', PERCENT: '%', COUNT: '개', DAYS: '일' }
  return `${metric.value.toLocaleString('ko-KR', { maximumFractionDigits: 10 })}${units[metric.unit] ?? ''}`
}

function Bubble({
  children,
  mine = false,
  wide = false,
}: {
  children: ReactNode
  mine?: boolean
  wide?: boolean
}) {
  return (
    <div
      style={{
        display: 'flex',
        gap: 10,
        alignItems: 'flex-start',
        justifyContent: mine ? 'flex-end' : 'flex-start',
        animation: 'lfRise .28s cubic-bezier(.22,.8,.2,1) both',
      }}
    >
      {!mine && (
        <span
          style={{
            width: 34,
            height: 34,
            flex: '0 0 auto',
            borderRadius: 17,
            display: 'inline-flex',
            alignItems: 'center',
            justifyContent: 'center',
            background: 'var(--ink-900)',
            color: 'var(--white)',
            font: "400 15px/1 'Song Myung', var(--font-serif)",
          }}
        >
          앞
        </span>
      )}
      <div
        style={{
          maxWidth: wide ? 620 : 520,
          boxSizing: 'border-box',
          padding: mine ? '13px 16px' : '18px 20px',
          background: mine ? 'var(--ink-900)' : 'var(--ivory-100)',
          color: mine ? 'var(--white)' : 'var(--text-body)',
          display: 'flex',
          flexDirection: 'column',
          gap: 12,
          overflowWrap: 'anywhere',
        }}
      >
        {children}
      </div>
    </div>
  )
}

function Answer({
  response,
  context,
  onAsk,
  disabled,
}: {
  response: ChatAnswer
  context: ChatContext
  onAsk: (question: string) => void
  disabled: boolean
}) {
  const sources = response.sources ?? []
  return (
    <Bubble wide>
      <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
        {sources.map((source) => (
          <span
            key={source.sourceId}
            style={{
              padding: '3px 8px',
              background: 'var(--white)',
              border: '1px solid var(--line)',
              font: 'var(--fw-bold) 10px/1.5 var(--font-ui)',
              color: 'var(--text-muted)',
            }}
          >
            {source.label}
          </span>
        ))}
      </div>
      <span style={body}>
        {response.answerStatus === 'VERIFIED' && response.answer
          ? response.answer
          : response.notice ||
            (response.answerStatus === 'DISCARDED'
              ? '답변을 근거와 확인할 수 없어 표시하지 않습니다.'
              : '지금은 AI 설명을 제공할 수 없습니다. 확인된 근거만 표시합니다.')}
      </span>
      {response.metrics?.length > 0 && (
        <div
          style={{
            display: 'flex',
            flexDirection: 'column',
            background: 'var(--white)',
            border: '1px solid var(--line)',
          }}
        >
          {response.metrics.map((metric, index) => (
            <div
              key={`${metric.code}-${index}`}
              style={{
                display: 'flex',
                alignItems: 'baseline',
                gap: 12,
                padding: '11px 14px',
                borderTop: index ? '1px solid var(--line-soft)' : 'none',
              }}
            >
              <div
                style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}
              >
                <span
                  style={{
                    font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)',
                    color: 'var(--text-muted)',
                  }}
                >
                  {metric.label}
                </span>
                <span style={small}>
                  {metric.period?.from && metric.period?.to
                    ? `${metric.period.from} ~ ${metric.period.to}`
                    : '기준 기간 미제공'}
                </span>
                <span style={small}>
                  {metric.sourceIds
                    ?.map((id) => sources.find((source) => source.sourceId === id)?.label)
                    .filter(Boolean)
                    .join(' · ') || '근거 출처 미제공'}
                </span>
              </div>
              <span
                style={{
                  font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-num)',
                  fontVariantNumeric: 'tabular-nums',
                  whiteSpace: 'nowrap',
                  color: metric.value < 0 ? '#D92D20' : 'var(--text-title)',
                }}
              >
                {metricValue(metric)}
              </span>
            </div>
          ))}
        </div>
      )}
      <span style={small}>
        질문 기준 · {dateTime(context.basis.asOf)}
        {context.basis.stale ? ' · 오래된 계획 기준' : ''}
      </span>
      {sources.length > 0 && (
        <details style={small}>
          <summary style={{ cursor: 'pointer' }}>근거와 출처 확인</summary>
          {sources.map((source) => (
            <div key={source.sourceId} style={{ marginTop: 6 }}>
              <span>
                {source.type === 'STORE'
                  ? '내 가게'
                  : source.type === 'PLAN'
                    ? '저장 계획'
                    : '외부 자료'}{' '}
                · {source.label}
              </span>
              {source.reference?.version != null && (
                <span> · 기준 버전 {source.reference.version}</span>
              )}
              <div>이 출처의 원본 화면 이동은 아직 연결되지 않았습니다.</div>
            </div>
          ))}
        </details>
      )}
      {(response.warnings ?? []).map((warning, index) => (
        <span key={`${warning.code}-${index}`} style={small}>
          {warningMessages[warning.code] ?? '자료 일부를 확인할 수 없습니다.'}
          {warning.retryable ? ' 다시 질문할 수 있습니다.' : ''}
        </span>
      ))}
      {(response.limitations ?? []).map((limit, index) => (
        <span key={index} style={small}>
          {limit}
        </span>
      ))}
      {response.followUpQuestions?.length > 0 && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
          <span style={{ ...small, fontSize: 10 }}>이어서 물어보기</span>
          {response.followUpQuestions.map((question, index) => (
            <button
              type="button"
              key={index}
              disabled={disabled || question.length > 1000}
              onClick={() => onAsk(question)}
              style={{
                ...textButton,
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                padding: '11px 14px',
                textAlign: 'left',
              }}
            >
              <span style={{ flex: 1, minWidth: 0 }}>{question}</span>
              <span style={{ color: 'var(--brand)' }}>›</span>
            </button>
          ))}
        </div>
      )}
    </Bubble>
  )
}

/** The original AiChat layout, with API data replacing prepared answers (FE-024). */
export function PrototypeAiChat() {
  const chat = useAiChat()
  const [text, setText] = useState('')
  const [page, setPage] = useState(0)
  const [inputScope, setInputScope] = useState(chat.scopeId)
  const feedRef = useRef<HTMLDivElement>(null)
  if (inputScope !== chat.scopeId) {
    setInputScope(chat.scopeId)
    setText('')
    setPage(0)
  }
  useEffect(() => {
    if (feedRef.current) feedRef.current.scrollTop = feedRef.current.scrollHeight
  }, [chat.messages.length, chat.pending, chat.failure])
  const ask = (question: string) => {
    if (chat.send(question)) setText('')
  }
  const suggestions = chat.context?.suggestedQuestions ?? []
  const categories =
    page === 0
      ? [
          {
            title: '매출과 남는 돈',
            icon: 'money',
            question: suggestions.find((q) => !/재료비|지출|비용|정산|입금/.test(q)),
            note: '현재 질의 범위에서 추천된 질문이 없습니다.',
          },
          {
            title: '지출 구조',
            icon: 'box',
            question: suggestions.find((q) => /재료비|지출|비용/.test(q)),
            note: '현재 질의 범위에서 추천된 질문이 없습니다.',
          },
          {
            title: '정산과 입금',
            icon: 'store',
            question: suggestions.find((q) => /정산|입금/.test(q)),
            note: '현재 질의 범위에서 추천된 질문이 없습니다.',
          },
          { title: '내가 세운 계획', icon: 'bolt', question: undefined, note: planNotice },
        ]
      : [
          { title: '상권 진단', icon: 'store', question: undefined, note: externalNotice },
          { title: '동네 평균과 비교', icon: 'money', question: undefined, note: externalNotice },
          {
            title: '경쟁 현황',
            icon: 'people',
            question: undefined,
            note: '경쟁 점포별 자료는 제공되지 않습니다.',
          },
          {
            title: '배달과 온라인',
            icon: 'megaphone',
            question: undefined,
            note: '배달·SNS 상권 자료는 연결되지 않았습니다.',
          },
          {
            title: '유동인구와 행사',
            icon: 'bolt',
            question: undefined,
            note: '유동인구·행사 자료는 연결되지 않았습니다.',
          },
        ]
  const disabled = !chat.ready || chat.pending
  return (
    <div
      style={{
        flex: 1,
        minWidth: 0,
        minHeight: 0,
        display: 'flex',
        flexDirection: 'column',
        gap: 16,
      }}
    >
      <div
        ref={feedRef}
        aria-label="AI 대화"
        style={{
          flex: 1,
          minHeight: 0,
          maxHeight: 500,
          overflowY: 'auto',
          overflowX: 'hidden',
          display: 'flex',
          flexDirection: 'column',
          gap: 16,
          paddingRight: 6,
        }}
      >
        <Bubble wide>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
            <span
              style={{
                font: '700 19px/1.5 var(--font-ui)',
                color: 'var(--text-title)',
                letterSpacing: '-.01em',
              }}
            >
              안녕하세요, 앞서가게예요.
            </span>
            <span style={{ ...body, lineHeight: 1.75, color: 'var(--text-muted)' }}>
              선택한 가게의 확인된 자료를 근거로 답해드려요. 아래에서 궁금한 주제를 고르거나, 직접
              물어보셔도 돼요.
            </span>
          </div>
          <div style={{ display: 'flex', gap: 6 }}>
            {['내 가게 데이터', '우리 동네 상권'].map((title, index) => (
              <button
                key={title}
                type="button"
                aria-pressed={page === index}
                onClick={() => setPage(index)}
                style={{
                  all: 'unset',
                  cursor: 'pointer',
                  flex: 1,
                  textAlign: 'center',
                  padding: '10px 0',
                  background: page === index ? 'var(--ink-900)' : 'var(--white)',
                  border: `1px solid ${page === index ? 'var(--ink-900)' : 'var(--line)'}`,
                  color: page === index ? 'var(--white)' : 'var(--text-muted)',
                  font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)',
                  transition: 'background .16s, color .16s',
                }}
              >
                {title}
              </button>
            ))}
          </div>
          <span style={small}>
            {page === 0 ? '조회 가능한 가게 자료에 따라 추천 질문이 달라집니다.' : externalNotice}
          </span>
          <div
            key={page}
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(3, minmax(0, 1fr))',
              gap: 8,
              animation: 'lfRise .26s cubic-bezier(.22,.8,.2,1) both',
            }}
          >
            {categories.map((category) => (
              <button
                key={category.title}
                type="button"
                disabled={disabled || !category.question}
                onClick={() => category.question && ask(category.question)}
                style={{
                  all: 'unset',
                  cursor: !disabled && category.question ? 'pointer' : 'not-allowed',
                  boxSizing: 'border-box',
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 8,
                  padding: '15px 14px 13px',
                  background: 'var(--white)',
                  border: '1px solid var(--line)',
                  opacity: !category.question ? 0.7 : 1,
                }}
              >
                <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span style={{ display: 'inline-flex', flex: '0 0 auto', color: 'var(--brand)' }}>
                    {prototypeWindow.lineIcon(category.icon, 17)}
                  </span>
                  <span
                    style={{
                      font: 'var(--fw-bold) var(--fs-sm)/1.35 var(--font-ui)',
                      color: 'var(--text-title)',
                      textWrap: 'pretty',
                    }}
                  >
                    {category.title}
                  </span>
                </span>
                <span style={{ ...small, lineHeight: 1.5, textWrap: 'pretty' }}>
                  {category.question ?? category.note}
                </span>
              </button>
            ))}
          </div>
          {chat.loading && (
            <span role="status" style={small}>
              질문에 사용할 가게 자료를 확인하고 있습니다.
            </span>
          )}
          {chat.notice && (
            <div role="alert" style={small}>
              {chat.notice}
              {chat.canRetryContext && (
                <div>
                  <button
                    type="button"
                    onClick={() => void chat.retryContext()}
                    disabled={chat.loading}
                    style={textButton}
                  >
                    질의 범위 다시 확인
                  </button>
                </div>
              )}
            </div>
          )}
          {chat.context && (
            <span style={small}>
              데이터 기준 · {dateTime(chat.context.basis.asOf)}
              {chat.context.basis.stale ? ' · 오래된 기준입니다.' : ''}
            </span>
          )}
        </Bubble>
        {chat.messages.map((message, index) =>
          message.kind === 'user' ? (
            <Bubble mine key={index}>
              <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.5 var(--font-ui)' }}>
                {message.content}
              </span>
            </Bubble>
          ) : (
            <Answer
              key={index}
              response={message.response}
              context={message.context}
              onAsk={ask}
              disabled={disabled}
            />
          ),
        )}
        {chat.pending && (
          <Bubble>
            <span
              role="status"
              aria-label="답변을 확인하고 있습니다"
              style={{ display: 'flex', alignItems: 'center', gap: 6, padding: '2px 0' }}
            >
              {[0, 1, 2].map((index) => (
                <span
                  key={index}
                  style={{
                    width: 6,
                    height: 6,
                    borderRadius: 3,
                    background: 'var(--ink-300)',
                    animation: `lfPulse 1s ease-in-out ${index * 0.16}s infinite`,
                  }}
                />
              ))}
            </span>
          </Bubble>
        )}
        {chat.failure && (
          <Bubble wide>
            <div role="alert" style={body}>
              {chat.failure.message}
            </div>
            {chat.failure.retryable && (
              <button
                type="button"
                disabled={disabled}
                onClick={() => chat.retry()}
                style={textButton}
              >
                질문 다시 보내기
              </button>
            )}
          </Bubble>
        )}
      </div>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
        <span style={small}>
          {chat.context?.retentionNotice || '대화는 이 화면을 벗어나면 사라집니다.'}
        </span>
        <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
          <input
            aria-label="AI에게 질문"
            value={text}
            onChange={(event) => setText(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === 'Enter' && !event.nativeEvent.isComposing) ask(text)
            }}
            placeholder="예: 이번 달 남는 돈이 얼마야?"
            style={{
              all: 'unset',
              boxSizing: 'border-box',
              flex: 1,
              minWidth: 180,
              padding: '15px 18px',
              background: 'var(--white)',
              border: '1px solid var(--line-strong)',
              font: 'var(--fw-regular) var(--fs-body)/1.4 var(--font-ui)',
              color: 'var(--text-title)',
            }}
          />
          <DS.Button
            variant="primary"
            size="lg"
            disabled={disabled || !text.trim() || text.trim().length > 1000}
            onClick={() => ask(text)}
          >
            물어보기
          </DS.Button>
          {chat.messages.length > 0 && (
            <DS.Button
              variant="secondary"
              size="lg"
              onClick={() => {
                chat.clear()
                setText('')
              }}
            >
              대화 지우기
            </DS.Button>
          )}
          {text.trim().length > 1000 && (
            <span role="alert" style={{ ...small, flexBasis: '100%' }}>
              질문은 1,000자까지 보낼 수 있습니다.
            </span>
          )}
        </div>
        <label style={small}>
          <input type="checkbox" disabled checked={false} readOnly /> 외부 상권 자료 사용 ·{' '}
          {externalNotice}
        </label>
        <span style={small}>
          AI에게는 계좌번호 없이 요약만 전달해요. 새로고침·화면 이탈·로그아웃 시 대화가 사라집니다.
        </span>
      </div>
    </div>
  )
}
