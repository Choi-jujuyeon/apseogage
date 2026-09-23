import { useEffect, useState } from 'react'
import './simulationGuide.css'

const steps = [
  {
    label: '카드 고르기',
    title: '하고 싶은 일을\n카드로 골라요.',
    description:
      '직원 채용, 장비 구입, 광고 시작. 가게에서 바꾸고 싶은 일을 고르고 내 계획에 맞는 금액을 입력하세요.',
    tip: '이미 쓰고 있는 비용과 새로 추가할 비용을 구분해 주세요.',
  },
  {
    label: '기간 정하기',
    title: '언제부터, 얼마나\n할지 정해요.',
    description:
      '한 번만 하는 일인지, 여러 달 이어지는 일인지 정하세요. 시작할 달과 지속 기간을 선택하면 계획의 일정이 만들어져요.',
    tip: '장비 구입은 한 번, 직원 채용은 여러 달처럼 실제 계획에 맞춰요.',
  },
  {
    label: '유형 정하기',
    title: '우리 가게에 맞는\n운영 기준을 골라요.',
    description:
      '지키기형과 최고 매출형 중 선택하세요. 지키기형에서는 남겨 둘 돈의 비율을 확인하고, 그 기준에 맞춰 배치와 예상 잔액을 비교해요.',
    tip: '유형을 고른 뒤에도 배치 화면에서 계획을 조정할 수 있어요.',
  },
  {
    label: '카드 배치하기',
    title: '달력에 놓고,\n변화를 비교해요.',
    description:
      '카드를 원하는 달로 옮기고 효과를 확인하세요. 배치를 바꾸며 월말 예상 잔액이 어떻게 달라지는지 살펴보세요.',
    tip: '미리보기 자료가 준비되면 그래프가 표시돼요. 고정한 카드는 추천 배치에서도 위치를 유지해요.',
  },
  {
    label: '결과 보기',
    title: '결과를 확인하고\n내 계획으로 저장해요.',
    description:
      '배치를 저장한 뒤 결과 보기를 누르면 계획을 반영한 결과를 볼 수 있어요. 월별 예상 잔액을 확인하고, 다시 보고 싶은 계획은 이름을 붙여 저장하세요.',
    tip: '예상 결과는 입력한 자료와 가정에 따라 달라져요. 실행 전 비용·정산·지급 조건을 확인해 주세요.',
  },
]

export function GuideArt({ step }: { step: number }) {
  return (
    <div className="sim-guide-art" aria-hidden="true">
      <span className="sim-guide-example">사용 방법 예시</span>
      {step === 0 ? (
        <div className="sim-guide-cards">
          {['직원 채용', '장비 구입', '광고 시작'].map((label, i) => (
            <div className={`sim-guide-card card-${i}`} key={label}>
              <span className="sim-guide-card-icon">{['＋', '▦', '↗'][i]}</span>
              <strong>{label}</strong>
              <span>내 가게의 다음 계획</span>
              <b>{i === 1 ? '✓ 선택' : '＋ 담기'}</b>
            </div>
          ))}
        </div>
      ) : null}
      {step === 1 || step === 3 ? (
        <div className="sim-guide-calendar">
          <div className="sim-guide-calendar-title">
            <strong>{step === 1 ? '직원 채용' : '내 계획의 시간표'}</strong>
            <span>{step === 1 ? '3개월 동안' : '드래그해서 배치'}</span>
          </div>
          <div className="sim-guide-months">
            {['1월', '2월', '3월', '4월', '5월', '6월'].map((m) => (
              <span key={m}>{m}</span>
            ))}
          </div>
          <div className="sim-guide-grid">
            <div className="sim-guide-band">직원 채용 · 3개월</div>
            {step === 3 ? <div className="sim-guide-band equipment">장비 구입</div> : null}
          </div>
          <span className="sim-guide-art-note">시작하는 달과 이어지는 기간을 한눈에</span>
        </div>
      ) : null}
      {step === 2 ? (
        <div className="sim-guide-policies">
          {['지키기형', '최고 매출형'].map((label, i) => (
            <div key={label} className={i === 1 ? 'selected' : ''}>
              <span>{['▱', '↗'][i]}</span>
              <strong>{label}</strong>
              {i === 1 ? <b>✓</b> : null}
            </div>
          ))}
          <span className="sim-guide-art-note">가게 운영에 맞는 기준 선택</span>
        </div>
      ) : null}
      {step === 4 ? (
        <div className="sim-guide-result">
          <div>
            <span>계획을 반영한 예상 잔액</span>
            <strong>앞으로의 흐름을 확인해요</strong>
          </div>
          <div className="sim-guide-bars">
            {[44, 59, 38, 66, 78, 91].map((height, i) => (
              <span key={i} style={{ height: `${height}%` }} />
            ))}
          </div>
          <div className="sim-guide-result-footer">
            <span>월별 비교</span>
            <b>✓ 내 계획 저장</b>
          </div>
        </div>
      ) : null}
    </div>
  )
}

export function SimulationGuide({
  onStart,
  onClose,
  review = false,
}: {
  onStart?: () => void
  onClose?: () => void
  review?: boolean
}) {
  const [step, setStep] = useState(0)
  const [paused, setPaused] = useState(false)
  const [hovered, setHovered] = useState(false)
  const [focused, setFocused] = useState(false)
  const [reduced, setReduced] = useState(false)
  useEffect(() => {
    const media = window.matchMedia?.('(prefers-reduced-motion: reduce)')
    if (!media) return
    const update = () => setReduced(media.matches)
    update()
    media.addEventListener('change', update)
    return () => media.removeEventListener('change', update)
  }, [])
  useEffect(() => {
    if (paused || hovered || focused || reduced) return
    const timer = window.setInterval(() => {
      if (!document.hidden) setStep((v) => (v + 1) % steps.length)
    }, 5000)
    return () => window.clearInterval(timer)
  }, [paused, hovered, focused, reduced, step])
  const current = steps[step]!
  return (
    <section
      className={'sim-guide' + (review ? ' sim-guide-review' : '')}
      aria-label="시뮬레이션 사용 가이드"
      aria-roledescription="캐러셀"
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onFocusCapture={() => setFocused(true)}
      onBlurCapture={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget)) setFocused(false)
      }}
    >
      <header className="sim-guide-header">
        <div>
          <span className="sim-guide-eyebrow">SIMULATION GUIDE</span>
          <h2>생각하던 계획, 먼저 돌려보세요.</h2>
          <p>다섯 단계로 우리 가게의 다음 선택을 준비해요.</p>
        </div>
        {review && (
          <button
            type="button"
            className="sim-guide-close"
            aria-label="사용법 닫기"
            onClick={onClose}
          >
            ×
          </button>
        )}
      </header>
      <div className="sim-guide-viewport">
        <div
          className="sim-guide-body sim-guide-slide"
          key={step}
          role="group"
          aria-label={current.label}
          aria-roledescription="슬라이드"
        >
          <div className="sim-guide-copy">
            <span className="sim-guide-eyebrow">{current.label}</span>
            <h3>{current.title}</h3>
            <p>{current.description}</p>
            <div className="sim-guide-tip">
              <b>알아두면 좋아요</b>
              <span>{current.tip}</span>
            </div>
          </div>
          <GuideArt step={step} />
        </div>
      </div>
      <footer className="sim-guide-footer">
        <nav className="sim-guide-paging" aria-label="안내 선택">
          <button
            type="button"
            aria-label="이전 안내"
            onClick={() => setStep((v) => (v + steps.length - 1) % steps.length)}
          >
            ←
          </button>
          <button
            type="button"
            aria-label="다음 안내"
            onClick={() => setStep((v) => (v + 1) % steps.length)}
          >
            →
          </button>
          <button
            type="button"
            className="sim-guide-pause"
            aria-label={paused ? '자동 넘김 재생' : '자동 넘김 일시정지'}
            onClick={() => setPaused((v) => !v)}
          >
            {paused ? '▶' : 'Ⅱ'}
          </button>
        </nav>
        <button type="button" className="sim-guide-start" onClick={review ? onClose : onStart}>
          {review ? '편집으로 돌아가기' : '카드 고르러 가기'} <span>›</span>
        </button>
      </footer>
    </section>
  )
}
