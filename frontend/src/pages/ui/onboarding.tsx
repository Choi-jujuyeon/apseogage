// @ts-nocheck -- mechanically preserved v7 screen behavior; typed at the app boundary.
/* eslint-disable */
import React from 'react'
import { A, DS, prototypeWindow } from '@/shared/lib/prototype-runtime'
const LFASSET = A;
(function () {
  const { Panel, Button, Badge, TipBox, ProgressSteps, StatCard, GameCard, LineChart, InsightItem, Input } = prototypeWindow.DS;
  const A = n => LFASSET(n);

  prototypeWindow.OnboardSteps = function OnboardSteps({ step = 0 }) {
    const items = ['가게 연결', '거래 확인', '완료'];
    return (
      <div style={{ display: 'flex', alignItems: 'center', gap: 10, justifyContent: 'center' }}>
        {items.map((t, i) => (
          <React.Fragment key={t}>
            {i > 0 ? <span style={{ width: 46, height: 1, background: 'var(--line)' }} /> : null}
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 7 }}>
              <span style={{
                width: 20, height: 20, borderRadius: 'var(--radius-pill)', display: 'flex', alignItems: 'center', justifyContent: 'center',
                background: i <= step ? 'var(--blue-500)' : 'var(--ivory-100)', border: '1px solid ' + (i <= step ? 'var(--blue-500)' : 'var(--line)'),
                color: i <= step ? 'var(--white)' : 'var(--text-muted)', font: 'var(--fw-bold) 10px/1 var(--font-num)'
              }}>{i + 1}</span>
              <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: i <= step ? 'var(--text-title)' : 'var(--text-muted)' }}>{t}</span>
            </span>
          </React.Fragment>
        ))}
      </div>
    );
  };

  /* 소셜 로그인 버튼 (로그인·회원가입 공용) */
  prototypeWindow.SocialAuth = function SocialAuth({ onPick }) {
    const tile = {
      all: 'unset', cursor: 'pointer', width: 56, height: 56, flex: '0 0 auto',
      borderRadius: 16, overflow: 'hidden', boxSizing: 'border-box',
      display: 'flex', alignItems: 'center', justifyContent: 'center'
    };
    return (
      <span style={{ display: 'flex', gap: 14, justifyContent: 'center' }}>
        <button type="button" onClick={onPick} aria-label="토스 인증서로 계속하기" title="토스 인증서"
          style={{ ...tile, background: 'var(--white)', border: '1px solid var(--line)' }}>
          <img src={A('mark-toss.png')} width="34" height="34" alt="" />
        </button>
        <button type="button" onClick={onPick} aria-label="카카오톡 인증으로 계속하기" title="카카오톡 인증" style={tile}>
          <img src={A('mark-kakao.png')} width="56" height="56" alt="" />
        </button>
      </span>
    );
  };

  /* 비밀번호 찾기 — 모달 안에도, 페이지로도 쓰는 본문 */
  prototypeWindow.ResetPassword = function ResetPassword({ stage = 'ask', onStage, onClose }) {
    const [email, setEmail] = React.useState('chulsoo.kim@example.com');
    const [pw, setPw] = React.useState('');
    const [pw2, setPw2] = React.useState('');
    const go = k => (onStage ? onStage(k) : null);

    const H = ({ title, body }) => (
      <span style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
        <span style={{ font: '700 24px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>{title}</span>
        <span style={{ font: '400 14px/1.7 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>{body}</span>
      </span>
    );
    const Back = ({ label = '로그인으로 돌아가기' }) => (
      <button type="button" onClick={onClose} style={{
        all: 'unset', cursor: 'pointer', alignSelf: 'center', display: 'flex', alignItems: 'center', gap: 5,
        font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
      }}><span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)' }}>‹</span> {label}</button>
    );

    if (stage === 'sent') {
      return (
        <div style={{ width: 400, display: 'flex', flexDirection: 'column', gap: 22 }}>
          <H title="메일을 보냈어요" body={'재설정 링크를 ' + email + ' 로 보냈어요. 링크는 30분 동안 쓸 수 있어요.'} />
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10, padding: '16px 18px', border: '1px solid var(--line)', borderRadius: 'var(--radius-md)' }}>
            {['메일함에서 앞서가게 메일을 열어주세요', '[비밀번호 새로 만들기] 버튼을 누르면 이 창으로 돌아와요'].map((t, k) => (
              <span key={t} style={{ display: 'flex', alignItems: 'flex-start', gap: 8 }}>
                <span style={{
                  width: 16, height: 16, flex: '0 0 auto', marginTop: 1, borderRadius: 8,
                  border: '1px solid var(--line-strong)', display: 'flex', alignItems: 'center', justifyContent: 'center',
                  font: 'var(--fw-bold) 9px/1 var(--font-num)', color: 'var(--text-muted)'
                }}>{k + 1}</span>
                <span style={{ font: 'var(--fw-regular) 14px/1.5 var(--font-ui)', color: 'var(--text-body)' }}>{t}</span>
              </span>
            ))}
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <Button variant="primary" size="lg" full trailing="›" onClick={() => go('new')}>메일 확인했어요</Button>
            <span style={{ textAlign: 'center', font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
              메일이 안 보이면 스팸함을 확인해주세요. <a href="#resend">다시 보내기</a>
            </span>
            <Back />
          </div>
        </div>
      );
    }

    if (stage === 'new') {
      const rules = [['8자 이상', pw.length >= 8], ['영문과 숫자를 함께', /[a-zA-Z]/.test(pw) && /[0-9]/.test(pw)], ['두 번 입력한 값이 같음', !!pw && pw === pw2]];
      return (
        <div style={{ width: 400, display: 'flex', flexDirection: 'column', gap: 22 }}>
          <H title="새 비밀번호를 정해주세요" body="앞으로 이 비밀번호로 로그인해요." />
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <Input label="새 비밀번호" type="password" placeholder="8자 이상, 영문·숫자 포함" value={pw} onChange={e => setPw(e.target.value)} />
            <Input label="새 비밀번호 확인" type="password" placeholder="한 번 더 입력해주세요" value={pw2} onChange={e => setPw2(e.target.value)} />
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {rules.map(([t, ok]) => (
                <span key={t} style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                  <span style={{
                    width: 14, height: 14, flex: '0 0 auto', borderRadius: 2, display: 'flex', alignItems: 'center', justifyContent: 'center',
                    background: ok ? 'var(--ink-900)' : 'var(--white)', border: '1px solid ' + (ok ? 'var(--ink-900)' : 'var(--line-strong)'),
                    color: 'var(--white)', font: 'var(--fw-bold) 8px/1 var(--font-ui)'
                  }}>{ok ? '✓' : ''}</span>
                  <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: ok ? 'var(--text-body)' : 'var(--text-muted)' }}>{t}</span>
                </span>
              ))}
            </div>
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <Button variant="primary" size="lg" full trailing="›" onClick={onClose}>비밀번호 바꾸고 로그인</Button>
            <Back />
          </div>
        </div>
      );
    }

    return (
      <div style={{ width: 400, display: 'flex', flexDirection: 'column', gap: 22 }}>
        <H title="비밀번호를 잊으셨나요?" body="가입할 때 쓴 이메일을 알려주시면 재설정 링크를 보내드려요." />
        <Input label="이메일" placeholder="example@apseogage.kr" value={email} onChange={e => setEmail(e.target.value)} />
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          <Button variant="primary" size="lg" full trailing="›" onClick={() => go('sent')}>재설정 링크 받기</Button>
          <Back />
        </div>
      </div>
    );
  };

  /* 전체 구조 확인용 — 도화지에서 페이지로 펼쳐 봅니다 */
  prototypeWindow.ResetScreen = function ResetScreen({ stage, onStage, onClose }) {
    return (
      <prototypeWindow.Page align="center" justify="center" gap={0} header={<prototypeWindow.OnboardHeader />}>
        <prototypeWindow.ResetPassword stage={stage} onStage={onStage} onClose={onClose} />
      </prototypeWindow.Page>
    );
  };

  /* SCR-00 인트로 — 끝나면 로고가 헤더 자리로 줄어들며 로그인으로 넘어갑니다 */
  prototypeWindow.IntroScreen = function IntroScreen({ onNext, autoAdvance = true }) {
    const [run, setRun] = React.useState(0);
    const [phase, setPhase] = React.useState('play');
    const STRIPE = "repeating-linear-gradient(90deg, #E8442C 0 1.5%, #FFFFFF 1.5% 2%, #FFD23F 2% 3.3%, #FFFFFF 3.3% 3.8%, #EB467E 3.8% 5.2%, #FFFFFF 5.2% 5.8%, #12A26B 5.8% 7%, #FFFFFF 7% 7.6%, #2967D8 7.6% 9.2%, #FFFFFF 9.2% 9.8%)";
    const D = 4.2;

    React.useEffect(() => {
      setPhase('play');
      if (!autoAdvance) return;
      const a = setTimeout(() => setPhase('morph'), (D + 0.5) * 1000);
      const b = setTimeout(() => onNext && onNext(), (D + 0.5 + 0.95) * 1000);
      return () => { clearTimeout(a); clearTimeout(b); };
    }, [run, autoAdvance]);

    const morph = phase === 'morph';
    /* 인트로 로고 중심 (640, 387) → 헤더 로고 중심 (92, 75) */
    const groupStyle = {
      position: 'absolute', inset: 0, zIndex: 5,
      transformOrigin: '640px 387px',
      transform: morph ? 'translate(-548px, -312px) scale(.167)' : 'none',
      transition: 'transform .95s cubic-bezier(.6,0,.2,1)'
    };
    const wordBase = {
      position: 'absolute', inset: 0, display: 'flex', alignItems: 'center', justifyContent: 'center',
      paddingTop: '2%', boxSizing: 'border-box', fontFamily: "'Song Myung', serif",
      fontSize: 132, lineHeight: 1, whiteSpace: 'nowrap'
    };

    return (
      <div key={run} onClick={() => { if (!morph) onNext && onNext(); }} style={{
        width: '100%', minWidth: 1280, minHeight: 'var(--app-h, 100vh)', position: 'relative', background: 'var(--white)',
        boxSizing: 'border-box', overflow: 'hidden', cursor: morph ? 'default' : 'pointer'
      }}>
        {/* 다음 화면을 아래에 깔아 두고 밝아지게 합니다 */}
        {morph ? (
          <div style={{
            position: 'absolute', inset: 0, opacity: 0, pointerEvents: 'none',
            animation: 'lfFadeIn .55s ease-out .3s forwards'
          }}>
            <prototypeWindow.LoginScreen hideLogo onNext={() => {}} onSignup={() => {}} onReset={() => {}} />
          </div>
        ) : null}

        {/* 색동 띠 */}
        <div style={{
          position: 'absolute', inset: 0, backgroundImage: STRIPE, backgroundSize: '200% 100%',
          opacity: morph ? 0 : 1, transition: 'opacity .3s',
          animation: 'agBandA ' + D + 's cubic-bezier(.4,0,.2,1) both, agDrift2 ' + D + 's linear both'
        }} />

        <div style={groupStyle}>
          {/* 지붕 그래프 */}
          <svg viewBox="0 0 348 132" fill="none" style={{
            position: 'absolute', left: '55%', top: '33%', width: '19%',
            opacity: morph ? 0 : 1, transition: 'opacity .45s ease-out',
            animation: 'agGraphInR ' + D + 's cubic-bezier(.2,.7,.2,1) both'
          }}>
            <g transform="rotate(9 174 66)">
              <path d="M12 74 C 48 70, 84 48, 112 18 C 134 44, 156 62, 180 64 C 206 66, 228 48, 248 24 C 268 52, 296 82, 320 104"
                stroke="#171514" strokeWidth="11" strokeDasharray="24 15" strokeLinecap="round" fill="none" />
              <circle r="13" fill="#E8442C" style={{
                offsetPath: "path('M12 74 C 48 70, 84 48, 112 18 C 134 44, 156 62, 180 64 C 206 66, 228 48, 248 24')",
                animation: 'agDot3 ' + D + 's cubic-bezier(.45,0,.15,1) both'
              }} />
            </g>
          </svg>

          {/* 색동으로 채워진 글자 */}
          <div style={{
            ...wordBase, color: 'transparent', WebkitBackgroundClip: 'text', backgroundClip: 'text',
            backgroundImage: STRIPE, backgroundSize: '200% 100%',
            animation: 'agStripeIn ' + D + 's ease-out both, agDrift2 ' + D + 's linear both'
          }}>앞서가게</div>

          {/* 정착한 글자 */}
          <div style={{ ...wordBase, color: '#171514', animation: 'agColorIn ' + D + 's ease-out both' }}>
            <span style={{ color: '#E8442C' }}>앞서</span>가게
          </div>
        </div>

        {/* 카피 — 모핑이 시작되면 먼저 사라집니다 */}
        <div style={{
          position: 'absolute', left: 0, right: 0, bottom: 118,
          display: 'flex', justifyContent: 'center',
          opacity: morph ? 0 : undefined,
          animation: morph ? 'none' : 'agTail ' + D + 's cubic-bezier(.2,.8,.2,1) both',
          transition: 'opacity .3s ease-out'
        }}>
          <span style={{ font: '400 19px/1.7 var(--font-ui)', color: 'var(--text-muted)', textAlign: 'center' }}>
            카드 단말기와 통장을 이어, 앞으로 1년의 현금을 미리 봅니다.
          </span>
        </div>

        {!autoAdvance ? (
          <span style={{
            position: 'absolute', right: 24, bottom: 20,
            font: '400 12px/1 var(--font-ui)', color: 'var(--ink-300)'
          }}>화면을 누르면 다시 재생돼요</span>
        ) : null}
      </div>
    );
  };

  /* SCR-01 로그인 — 처음 들어왔을 때 */
  prototypeWindow.LoginScreen = function LoginScreen({ onNext, onSignup, onReset, hideLogo }) {
    const [email, setEmail] = React.useState('chulsoo.kim@example.com');
    const [pw, setPw] = React.useState('');
    const [keep, setKeep] = React.useState(true);
    return (
      <prototypeWindow.Page align="center" justify="center" gap={26} header={<prototypeWindow.OnboardHeader hideLogo={hideLogo} />}>
        <p style={{ margin: 0, font: 'var(--fw-bold) var(--fs-h2)/1.4 var(--font-ui)', color: 'var(--text-title)' }}>로그인</p>
        <div style={{ width: 420, display: 'flex', flexDirection: 'column', gap: 14 }}>
          <Input label="이메일" placeholder="example@apseogage.kr" value={email} onChange={e => setEmail(e.target.value)} />
          <Input label="비밀번호" type="password" placeholder="비밀번호를 입력해주세요" value={pw} onChange={e => setPw(e.target.value)} />
          <span style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <button type="button" onClick={() => setKeep(v => !v)} style={{
              all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8, flex: 1
            }}>
              <span style={{
                width: 16, height: 16, flex: '0 0 auto', borderRadius: 2, display: 'flex', alignItems: 'center', justifyContent: 'center',
                background: keep ? 'var(--ink-900)' : 'var(--white)', border: '1px solid ' + (keep ? 'var(--ink-900)' : 'var(--line-strong)'),
                color: 'var(--white)', font: 'var(--fw-bold) 9px/1 var(--font-ui)'
              }}>{keep ? '✓' : ''}</span>
              <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.5 var(--font-ui)', color: 'var(--text-body)' }}>로그인 상태 유지</span>
            </button>
            <a href="#reset" onClick={e => { e.preventDefault(); onReset && onReset(); }} style={{ font: 'var(--fw-regular) var(--fs-sm)/1.5 var(--font-ui)' }}>비밀번호 찾기</a>
          </span>
          <Button variant="primary" size="lg" trailing="›" full onClick={onNext}>로그인</Button>
          <span style={{ paddingTop: 6 }}><prototypeWindow.SocialAuth onPick={onNext} /></span>
          <span style={{ textAlign: 'center', font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
            계정이 없으신가요? <a href="#signup" onClick={e => { e.preventDefault(); onSignup && onSignup(); }}>회원가입</a>
          </span>
        </div>
      </prototypeWindow.Page>
    );
  };

  /* SCR-01b 회원가입 */
  prototypeWindow.SignupScreen = function SignupScreen({ onNext, onLogin }) {
    const [email, setEmail] = React.useState('');
    const [pw, setPw] = React.useState('');
    const [pw2, setPw2] = React.useState('');
    const [agree, setAgree] = React.useState(true);
    return (
      <prototypeWindow.Page align="center" justify="center" gap={26} header={<prototypeWindow.OnboardHeader />}>
        <p style={{ margin: 0, font: 'var(--fw-bold) var(--fs-h2)/1.4 var(--font-ui)', color: 'var(--text-title)' }}>회원가입</p>
        <div style={{ width: 420, display: 'flex', flexDirection: 'column', gap: 14 }}>
          <Input label="이메일" placeholder="example@apseogage.kr" value={email} onChange={e => setEmail(e.target.value)} />
          <Input label="비밀번호" type="password" placeholder="8자 이상, 영문·숫자 포함" value={pw} onChange={e => setPw(e.target.value)} />
          <Input label="비밀번호 확인" type="password" placeholder="비밀번호를 다시 입력해주세요" value={pw2} onChange={e => setPw2(e.target.value)} />
          <button type="button" onClick={() => setAgree(v => !v)} style={{
            all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8, padding: '4px 0'
          }}>
            <span style={{
              width: 16, height: 16, flex: '0 0 auto', borderRadius: 2, display: 'flex', alignItems: 'center', justifyContent: 'center',
              background: agree ? 'var(--ink-900)' : 'var(--white)', border: '1px solid ' + (agree ? 'var(--ink-900)' : 'var(--line-strong)'),
              color: 'var(--white)', font: 'var(--fw-bold) 9px/1 var(--font-ui)'
            }}>{agree ? '✓' : ''}</span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.5 var(--font-ui)', color: 'var(--text-body)' }}>
              서비스 이용약관과 개인정보 처리방침에 동의해요. <span style={{ color: 'var(--text-muted)' }}>(필수)</span>
            </span>
          </button>
          <Button variant="primary" size="lg" trailing="›" full disabled={!agree} onClick={onNext}>가입하고 시작하기</Button>
          <span style={{ paddingTop: 6 }}><prototypeWindow.SocialAuth onPick={onNext} /></span>
          <span style={{ textAlign: 'center', font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
            이미 계정이 있으신가요? <a href="#login" onClick={e => { e.preventDefault(); onLogin && onLogin(); }}>로그인</a>
          </span>
        </div>
      </prototypeWindow.Page>
    );
  };

  /* SCR-02b 연결 안내 — 카드가 돌아가며 절차를 설명 */
  /* 연결 안내 그림 — 사장님 캐릭터 사진 + 선으로 그린 소품 */
  const INK = '#171514', SNOW = '#FAF8F5', RED = '#E8442C';
  const Mascot = ({ w = 178, flip = false }) => (
    <img src={LFASSET('mascot.png')} alt="" width={w}
      style={{ display: 'block', transform: flip ? 'scaleX(-1)' : 'none' }} />
  );
  const Prop = ({ children }) => (
    <svg viewBox="0 0 120 150" style={{ width: 108, height: 135, display: 'block', flex: '0 0 auto' }}>
      <g fill="none" stroke={INK} strokeWidth="5" strokeLinecap="round" strokeLinejoin="round">{children}</g>
    </svg>
  );
  const Scene = ({ prop, flip }) => (
    <span style={{
      width: '100%', height: '100%', display: 'flex', alignItems: 'center',
      justifyContent: 'center', gap: 4
    }}>
      <Mascot flip={flip} />
      {prop}
    </span>
  );

  const GUIDE_ART = {
    pos: <img src={LFASSET('guide-pos.png')} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }} />,
    bank: <img src={LFASSET('guide-bank.png')} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }} />,
    chart: <img src={LFASSET('guide-chart.png')} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover', display: 'block' }} />
  };

  const GUIDE_CARDS = [
    {
      art: 'pos',
      title: '매장 POS에 코드 한 번',
      body: '앞서가게가 드린 코드를 POS에 입력하면, 그 뒤로는 매출이 알아서 들어와요.'
    },
    {
      art: 'bank',
      title: '가게 돈이 오가는 계좌와 카드 연결',
      body: '인증 한 번으로 계좌 거래내역과 카드 사용내역까지 읽어옵니다. 돈을 옮기는 권한은 받지 않아요.'
    },
    {
      art: 'chart',
      title: '다음 열두 달이 보여요',
      body: '매달 반복되는 돈 흐름을 찾아, 언제 얼마가 비는지 미리 계산해드려요.'
    }
  ];

  prototypeWindow.ConnectIntro = function ConnectIntro({ onNext, onSkip }) {
    const [i, setI] = React.useState(0);
    const CARD = 420, GAP = 32, VIEW = 940;
    React.useEffect(() => {
      const t = setInterval(() => setI(v => (v + 1) % GUIDE_CARDS.length), 4200);
      return () => clearInterval(t);
    }, []);
    const shift = (VIEW - CARD) / 2 - i * (CARD + GAP);

    return (
      <prototypeWindow.Page align="center" justify="center" gap={0} header={<prototypeWindow.OnboardHeader />}>
        <div style={{ width: VIEW, display: 'flex', flexDirection: 'column', gap: 24, alignItems: 'center' }}>

          {/* 설명할 카드가 가운데로 들어옵니다 */}
          <div style={{ width: VIEW, overflow: 'hidden' }}>
            <div style={{
              display: 'flex', gap: GAP, alignItems: 'center',
              transform: 'translateX(' + shift + 'px)',
              transition: 'transform .58s cubic-bezier(.22,.8,.2,1)'
            }}>
              {GUIDE_CARDS.map((c, k) => {
                const on = k === i;
                return (
                  <button type="button" key={c.art} onClick={() => setI(k)} style={{
                    all: 'unset', cursor: 'pointer', width: CARD, flex: '0 0 auto',
                    height: 288, boxSizing: 'border-box', position: 'relative',
                    background: on ? 'var(--white)' : 'var(--ivory-100)',
                    border: '1px solid ' + (on ? 'var(--ink-900)' : 'var(--line)'),
                    borderRadius: 'var(--radius-md)', overflow: 'hidden',
                    opacity: on ? 1 : 0.32,
                    transform: on ? 'scale(1)' : 'scale(.9)',
                    transition: 'opacity .58s cubic-bezier(.22,.8,.2,1), transform .58s cubic-bezier(.22,.8,.2,1), background .4s, border-color .4s'
                  }}>
                    <span style={{ position: 'absolute', inset: 0, display: 'flex' }}>
                      {GUIDE_ART[c.art]}
                    </span>
                    <span style={{
                      position: 'absolute', top: 14, left: 16,
                      width: 24, height: 24, borderRadius: 12,
                      background: on ? 'var(--ink-900)' : 'var(--white)',
                      border: '1px solid ' + (on ? 'var(--ink-900)' : 'var(--line-strong)'),
                      color: on ? 'var(--white)' : 'var(--text-muted)',
                      display: 'flex', alignItems: 'center', justifyContent: 'center',
                      font: 'var(--fw-bold) 12px/1 var(--font-num)', transition: 'background .4s, color .4s'
                    }}>{k + 1}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {/* 가운데 카드의 제목과 설명 */}
          <div key={i} style={{
            width: 560, minHeight: 96, display: 'flex', flexDirection: 'column', gap: 8, alignItems: 'center', textAlign: 'center',
            animation: 'lfRise .5s cubic-bezier(.22,.8,.2,1) both'
          }}>
            <span style={{ font: '700 26px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>{GUIDE_CARDS[i].title}</span>
            <span style={{ font: '400 16px/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>{GUIDE_CARDS[i].body}</span>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
            {GUIDE_CARDS.map((g, k) => (
              <button type="button" key={g.art} onClick={() => setI(k)} aria-label={String(k + 1) + '번째 설명'} style={{
                all: 'unset', cursor: 'pointer', height: 4, width: k === i ? 30 : 10,
                background: k === i ? 'var(--ink-900)' : 'var(--line)',
                transition: 'width .5s cubic-bezier(.22,.8,.2,1), background .3s'
              }} />
            ))}
          </div>

          <div style={{ width: 420, display: 'flex', flexDirection: 'column', gap: 14, alignItems: 'center' }}>
            <Button variant="primary" size="lg" full trailing="›" onClick={onNext}>연결 시작하기</Button>
            <button type="button" onClick={onSkip || onNext} style={{
              all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 5,
              font: 'var(--fw-regular) var(--fs-sm)/1 var(--font-ui)', color: 'var(--text-muted)'
            }}>설명 건너뛰기 <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)' }}>›</span></button>
          </div>
        </div>
      </prototypeWindow.Page>
    );
  };

  /* SCR-02 가게 연결 — 싸피 금융망 API 흐름에 맞춘 순차 플로우
     POS  : 서비스 코드 → 매장 확인
     계좌 : MEMBER_01/02 사용자 인증키 → DEMAND_DEPOSIT_04 계좌 목록 조회 (목록이 곧 본인 계좌라 1원 인증은 두지 않음)
     카드 : CREDIT_CARD_07 내 카드 목록 조회 → CREDIT_CARD_12 청구서 조회 */
  const FIN_USER = { email: 'sajang@apseogage.kr', name: 'sajang', inst: '00100', key: 'a7f3-…-9c21' };

  /* DEMAND_DEPOSIT_04 응답 형태 — 은행명 · 계좌번호 · 상품구분코드(1 수시입출금 / 2 정기예금 / 3 정기적금 / 4 대출) · 계좌잔액 · 최종거래일 */
  const FIN_ACCOUNTS = [
    { bank: '국민은행', bankCode: '004', no: '****3456', product: '사업용 입출금통장', kindCode: '1', kind: '수시입출금', balance: '8,320,000', last: '2026.08.28', role: '사업용 입출금', on: true },
    { bank: '신한은행', bankCode: '088', no: '****0021', product: '정산 수령 통장', kindCode: '1', kind: '수시입출금', balance: '1,140,000', last: '2026.08.27', role: '카드·배달 정산 수령', on: true },
    { bank: '국민은행', bankCode: '004', no: '****8871', product: '소상공인 운영자금대출', kindCode: '4', kind: '대출', balance: '-24,000,000', last: '2026.08.25', role: '대출 상환', on: true },
    { bank: '카카오뱅크', bankCode: '090', no: '****7702', product: '개인 자유예금', kindCode: '2', kind: '정기예금', balance: '5,000,000', last: '2026.06.30', role: '개인 자금', on: false }
  ];

  /* CREDIT_CARD_07 응답 형태 — 카드사명 · 카드명 · 카드번호 · 출금계좌번호 · 출금날짜(요일) */
  const FIN_CARDS = [
    { issuer: '신한카드', name: '사업자 체크카드', no: '****3391', acct: '국민은행 ****3456', day: '수요일', on: true },
    { issuer: 'KB국민카드', name: '스타 비즈 신용카드', no: '****7742', acct: '국민은행 ****3456', day: '수요일', on: true },
    { issuer: '삼성카드', name: 'taptap O', no: '****1088', acct: '카카오뱅크 ****7702', day: '금요일', on: false }
  ];

  const CONNECT_STEPS = [
    {
      key: 'code', group: 'POS', q: '토스 POS에 이 코드를 입력해주세요',
      help: '앞서가게의 서비스 코드예요. 매장의 토스 POS에서 설정 → 기타설정 → 서비스 연동 → [서비스 코드로 연결]을 누르고 이 코드를 넣으면 연결이 끝나요.',
      codeBox: true,
      cta: '코드 넣었어요 · 다음', done: 'POS 연결 완료'
    },
    {
      key: 'verify', group: 'POS', q: '연결된 매장을 확인해주세요',
      help: '안녕하세요! 사장님 아래 가게 정보가 맞는지 확인해주세요.',
      detect: [
        ['매장명', prototypeWindow.SHOP.name],
        ['사업자등록번호', prototypeWindow.SHOP.biz],
        ['사업주명', prototypeWindow.SHOP.owner],
        ['주소', prototypeWindow.SHOP.addr]
      ],
      cta: '이 매장으로 시작하기', done: prototypeWindow.SHOP.name
    },
    {
      key: 'finlink', group: '계좌', q: '금융망에 사장님 계정을 연결할게요',
      finUser: true,
      help: '가입할 때 쓴 이메일로 인증키를 한 번 발급받으면, 계좌와 카드를 이 키로 불러옵니다.',
      api: 'MEMBER_01 계정 생성 · MEMBER_02 계정 조회',
      cta: '인증키 발급받기', done: '금융망 계정 연결'
    },
    {
      key: 'acctpick', group: '계좌', q: '불러온 계좌 중에서 골라주세요',
      acctPick: true,
      help: '가게 돈이 오가는 계좌만 켜두세요. 대출 계좌를 켜면 상환도 계산에 넣어드려요.',
      api: 'DEMAND_DEPOSIT_04 계좌 목록 조회 · DEMAND_DEPOSIT_07 계좌 잔액 조회 · DEMAND_DEPOSIT_12 계좌 거래내역 조회',
      cta: '이 계좌들로 연결하기', done: '계좌 연결 완료'
    },
    {
      key: 'cardpick', group: '카드', q: '카드도 같은 인증키로 불러왔어요',
      cardPick: true,
      help: '가게에서 쓰는 카드만 켜두세요. 켜둔 카드의 결제 내역과 청구서를 자동으로 받아옵니다.',
      api: 'CREDIT_CARD_07 내 카드 목록 조회 · CREDIT_CARD_10 카드 결제 내역 조회 · CREDIT_CARD_12 청구서 조회',
      cta: '이 카드들로 연결하기', done: '카드 연결 완료'
    },
    {
      key: 'delivery', group: '배달', q: '배달 정산 파일을 올려주세요',
      upload: true,
      help: '배달앱 정산은 불러올 수 없어서 파일로 받아요. 사장님 페이지에서 내려받은 정산 내역을 올리면 입금 일정으로 바꿔드려요.',
      cta: '이 파일로 시작하기', done: '배달 정산 연결'
    }
  ];

  /* 실제 POS 캡처를 받는 자리 — 주연님이 이미지를 끌어다 넣으면 저장됩니다 */
  const POS_SHOT_HINT = {
    menu: '토스 POS 설정 화면 캡처 (기타설정 → 서비스 연동)',
    connect: '서비스 연동 화면 캡처 ([서비스 코드로 연결] 버튼)',
    input: '서비스 코드 입력 화면 캡처'
  };

  prototypeWindow.ConnectScreen = function ConnectScreen({ onNext, stage: initial = 'idle', hold }) {
    const STAGE_AT = { toss: 1, fin: 2, bank: 3, card: 4, delivery: 5 };
    const startAt = initial === 'done' ? CONNECT_STEPS.length : (STAGE_AT[initial] || 0);
    const [step, setStep] = React.useState(startAt);
    const cur = CONNECT_STEPS[step];
    const [fetching, setFetching] = React.useState(false);
    const [drop, setDrop] = React.useState(false);
    const [reading, setReading] = React.useState(false);
    const [files, setFiles] = React.useState([]);
    const fileRef = React.useRef(null);
    const [accts, setAccts] = React.useState(FIN_ACCOUNTS);
    const [cards, setCards] = React.useState(FIN_CARDS);
    const toggleAcct = k => setAccts(v => v.map((a, i2) => (i2 === k ? Object.assign({}, a, { on: !a.on }) : a)));
    const toggleCard = k => setCards(v => v.map((c, i2) => (i2 === k ? Object.assign({}, c, { on: !c.on }) : c)));
    const APP_OF = n => (/배민|배달의민족|baemin/i.test(n) ? '배달의민족'
      : /쿠팡|coupang/i.test(n) ? '쿠팡이츠'
      : /요기요|yogiyo/i.test(n) ? '요기요' : '배달앱');
    const takeFiles = list => {
      const arr = Array.from(list || []).slice(0, 3);
      if (!arr.length) return;
      setReading(true);
      setTimeout(() => {
        setFiles(v => v.concat(arr.map((f, i3) => ({
          name: f.name,
          app: APP_OF(f.name),
          period: '2026.03 ~ 2026.08',
          rows: 48 + i3 * 6,
          sum: (3180000 + i3 * 420000).toLocaleString('ko-KR')
        }))));
        setReading(false);
      }, 1000);
    };
    const picked = accts.filter(a => a.on);
    const lead = picked[0] || accts[0];
    const pickedCards = cards.filter(c => c.on);
    React.useEffect(() => { setStep(startAt); }, [initial]);
    /* 목록을 불러오는 단계에서는 조회 중 상태를 먼저 보여줍니다 */
    React.useEffect(() => {
      const k = CONNECT_STEPS[step] && CONNECT_STEPS[step].key;
      if (k === 'acctpick' || k === 'cardpick') {
        setFetching(true);
        const id = setTimeout(() => setFetching(false), 1100);
        return () => clearTimeout(id);
      }
      setFetching(false);
    }, [step]);
    const allDone = step >= CONNECT_STEPS.length;
    const go = () => setStep(step + 1);

    /* 개발자센터에서 발급된 앱 고유 서비스 코드 (모든 매장 공통) */
    const code = 'ASG-4821-K9';

    /* 조회 중 — 응답을 기다리는 동안의 자리 */
    const skeleton = (label, n) => (
      <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        <span style={{ display: 'flex', alignItems: 'center', gap: 8, font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
          <span style={{
            width: 13, height: 13, borderRadius: 7, border: '1.5px solid var(--line-strong)',
            borderTopColor: 'var(--ink-900)', animation: 'lfSpin .7s linear infinite'
          }} />
          {label}
        </span>
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          {Array.from({ length: n }).map((_, k) => (
            <span key={k} style={{
              display: 'flex', alignItems: 'center', gap: 12, padding: '18px 2px',
              borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
            }}>
              <span style={{ width: 18, height: 18, flex: '0 0 auto', background: 'var(--ivory-100)' }} />
              <span style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 6 }}>
                <span style={{ width: '46%', height: 10, background: 'var(--ivory-100)' }} />
                <span style={{ width: '68%', height: 8, background: 'var(--ivory-100)' }} />
              </span>
              <span style={{ width: 76, height: 12, background: 'var(--ivory-100)' }} />
            </span>
          ))}
          <span style={{ borderTop: '1px solid var(--line)' }} />
        </div>
      </div>
    );

    const checkBox = on => (
      <span style={{
        width: 18, height: 18, flex: '0 0 auto', borderRadius: 3,
        display: 'flex', alignItems: 'center', justifyContent: 'center',
        background: on ? 'var(--ink-900)' : 'var(--white)',
        border: '1px solid ' + (on ? 'var(--ink-900)' : 'var(--line-strong)'),
        color: 'var(--white)', font: 'var(--fw-bold) 10px/1 var(--font-ui)'
      }}>{on ? '✓' : ''}</span>
    );

    const kindTag = t => (
      <span style={{
        flex: '0 0 auto', padding: '3px 7px', whiteSpace: 'nowrap',
        border: '1px solid ' + (t === '대출' ? 'var(--warn-line)' : 'var(--line)'),
        background: t === '대출' ? 'var(--warn-bg)' : 'transparent',
        font: 'var(--fw-bold) 10px/1.4 var(--font-ui)',
        color: t === '대출' ? 'var(--warn-text)' : 'var(--text-body)'
      }}>{t}</span>
    );

    return (
      <prototypeWindow.Page align="center" justify="center" gap={0} header={<prototypeWindow.OnboardHeader />}
        bodyStyle={{ padding: 0 }}>
        {/* 진행 단계 — 어느 단계에서나 같은 자리에 */}
        <span style={{
          position: 'absolute', top: 'calc(var(--topbar-h) + 40px)', left: 0, right: 0, zIndex: 5,
          display: 'flex', justifyContent: 'center', pointerEvents: 'none'
        }}>
          <span style={{ width: 560, pointerEvents: 'auto' }}>
            <div style={{ display: 'flex', gap: 12 }}>
              {[['카드 단말기', 'POS', 0, 2], ['카드·계좌 연결', '금융망', 2, 5], ['배달 정산', '배달', 5, 6]].map(([name, g, from, to], gi) => {
                const total = to - from;
                const filled = Math.max(0, Math.min(total, step - from));
                const state = step >= to ? 'done' : step >= from ? 'active' : 'todo';
                return (
                  <div key={g} style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 9 }}>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                      <span style={{
                        width: 21, height: 21, flex: '0 0 auto', borderRadius: 11,
                        display: 'flex', alignItems: 'center', justifyContent: 'center',
                        background: state === 'done' ? 'var(--decision-dot)' : state === 'active' ? 'var(--ink-900)' : 'var(--white)',
                        border: '1px solid ' + (state === 'todo' ? 'var(--line-strong)' : 'transparent'),
                        color: state === 'todo' ? 'var(--text-muted)' : 'var(--white)',
                        font: 'var(--fw-bold) 11px/1 var(--font-num)',
                        transition: 'background .24s, color .24s'
                      }}>{state === 'done' ? '✓' : gi + 1}</span>
                      <span style={{
                        flex: 1, minWidth: 0, font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)',
                        color: state === 'todo' ? 'var(--text-muted)' : 'var(--text-title)'
                      }}>{name}</span>
                      <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-num)', color: 'var(--text-muted)' }}>
                        {Math.min(filled, total)}/{total}
                      </span>
                    </span>
                    <span style={{ display: 'flex', gap: 3 }}>
                      {Array.from({ length: total }).map((_, k) => (
                        <span key={k} style={{
                          flex: 1, height: 4,
                          background: k < filled ? (state === 'done' ? 'var(--decision-dot)' : 'var(--ink-900)') : 'var(--line)',
                          transition: 'background .28s'
                        }} />
                      ))}
                    </span>
                  </div>
                );
              })}
            </div>
          </span>
        </span>
        <span style={{
          position: 'absolute', left: 0, right: 0, bottom: 0,
          top: 'calc(var(--topbar-h) + 72px)',
          display: 'flex', alignItems: 'center', justifyContent: 'center', padding: '40px 48px 96px', boxSizing: 'border-box',
          overflowY: 'auto'
        }}>
        <div style={{ position: 'relative', width: 560, flex: '0 0 auto', margin: 'auto 0', display: 'flex', flexDirection: 'column', gap: 22 }}>
        {hold ? (
          <span style={{
            position: 'absolute', inset: -20, zIndex: 30,
            display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', gap: 12,
            background: 'rgba(250,249,246,.9)', border: '1px dashed var(--line-strong)', boxSizing: 'border-box'
          }}>
            <span style={{
              width: 44, height: 44, display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
              border: '1.5px solid var(--ink-900)', color: 'var(--text-title)'
            }}>{prototypeWindow.lineIcon('lock', 22)}</span>
            <span style={{ font: '700 19px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>보류 중인 화면이에요</span>
            <span style={{
              width: 400, textAlign: 'center', textWrap: 'pretty',
              font: 'var(--fw-regular) var(--fs-sm)/1.7 var(--font-ui)', color: 'var(--text-muted)'
            }}>결정이 끝나면 다시 만들 예정이에요.</span>
            <span style={{
              padding: '5px 10px', border: '1px solid var(--line-strong)',
              font: 'var(--fw-bold) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)', letterSpacing: '.04em'
            }}>결정 대기</span>
          </span>
        ) : null}
          {/* 지금 답할 한 가지 */}
          {!allDone ? (
            <div key={cur.key} style={{
              display: 'flex', flexDirection: 'column', gap: 14,
              animation: 'lfRise .34s cubic-bezier(.2,.8,.2,1) both'
            }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                <span style={{ margin: '2px 0 0', font: '700 30px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', textWrap: 'pretty' }}>{cur.q}</span>
                <span style={{ marginTop: 2, font: 'var(--fw-regular) 15px/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>{cur.help}</span>
              </div>

              {cur.codeBox ? (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
                  <div style={{
                    display: 'flex', alignItems: 'center', gap: 14, padding: '20px 22px',
                    background: 'transparent', border: '1.5px solid #0064FF', borderRadius: 'var(--radius-md)'
                  }}>
                    <span style={{
                      width: 40, height: 40, flex: '0 0 auto', borderRadius: 10, background: 'transparent',
                      display: 'flex', alignItems: 'center', justifyContent: 'center'
                    }}>
                      <img src={A('mark-toss.png')} width="26" height="26" alt="" />
                    </span>
                    <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                      <span style={{ font: 'var(--fw-regular) 12px/1 var(--font-ui)', color: 'var(--text-muted)', letterSpacing: '.08em' }}>서비스 코드</span>
                      <span style={{ font: '700 26px/1.2 var(--font-num)', color: 'var(--brand)', letterSpacing: '.06em', fontVariantNumeric: 'tabular-nums' }}>{code}</span>
                    </span>
                    <Button variant="secondary" size="sm">복사</Button>
                  </div>
                  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 12 }}>
                    {[
                      ['설정 → 기타설정 → 서비스 연동', 'menu'],
                      ['[서비스 코드로 연결] 누르기', 'connect'],
                      ['위 코드 넣으면 연결 완료', 'input']
                    ].map(([t, kind], k) => (
                      <div key={t} style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                        <div style={{
                          aspectRatio: '4 / 3', background: 'var(--ivory-100)', border: '1px solid var(--line)',
                          borderRadius: 'var(--radius-md)', overflow: 'hidden', position: 'relative'
                        }}>
                          <image-slot id={'pos-shot-' + kind} shape="rect" fit="contain"
                            placeholder={POS_SHOT_HINT[kind]}></image-slot>
                        </div>
                        <span style={{ display: 'flex', alignItems: 'flex-start', gap: 7 }}>
                          <span style={{
                            width: 17, height: 17, flex: '0 0 auto', marginTop: 1, borderRadius: 9, background: 'var(--ink-900)',
                            display: 'flex', alignItems: 'center', justifyContent: 'center',
                            font: 'var(--fw-bold) 10px/1 var(--font-num)', color: 'var(--white)'
                          }}>{k + 1}</span>
                          <span style={{ font: 'var(--fw-regular) 13px/1.5 var(--font-ui)', color: 'var(--text-body)' }}>{t}</span>
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              ) : null}

              {cur.detect ? (
                <div style={{
                  background: 'var(--white)', border: '1px solid var(--line)',
                  padding: '22px 24px 20px', display: 'flex', flexDirection: 'column', gap: 2
                }}>
                  <span style={{
                    alignSelf: 'center', font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-muted)',
                    letterSpacing: '.22em', paddingBottom: 14
                  }}>토스 POS</span>
                  <span style={{ borderTop: '1px dashed var(--line-strong)', marginBottom: 12 }} />
                  {cur.detect.map(([k, v]) => (
                    <div key={k} style={{ display: 'flex', alignItems: 'baseline', gap: 8, padding: '6px 0' }}>
                      <span style={{ font: 'var(--fw-regular) 13px/1.5 var(--font-ui)', color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>{k}</span>
                      <span style={{ flex: 1, borderBottom: '1px dotted var(--line)', transform: 'translateY(-3px)' }} />
                      <span style={{ font: 'var(--fw-bold) 14px/1.5 var(--font-num)', color: 'var(--text-title)', textAlign: 'right' }}>{v}</span>
                    </div>
                  ))}
                  <span style={{ borderTop: '1px dashed var(--line-strong)', margin: '12px 0 0' }} />
                  <span style={{
                    alignSelf: 'center', paddingTop: 12, font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)'
                  }}>2026.08.28 14:03 조회</span>
                </div>
              ) : null}

              {/* MEMBER_01 — 이메일로 사용자 인증키 발급 */}
              {cur.finUser ? (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                  <div style={{
                    display: 'flex', flexDirection: 'column', gap: 12, padding: '18px 20px',
                    border: '1.5px solid var(--ink-900)'
                  }}>
                    {[['사용자 ID', FIN_USER.email], ['이름', FIN_USER.name], ['기관코드', FIN_USER.inst], ['사용자 인증키', FIN_USER.key]].map(([k, v], i3) => (
                      <span key={k} style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
                        <span style={{ width: 96, flex: '0 0 auto', font: 'var(--fw-regular) 12px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                        <span style={{
                          flex: 1, minWidth: 0, font: 'var(--fw-bold) 14px/1.5 var(--font-num)',
                          color: i3 === 3 ? 'var(--text-muted)' : 'var(--text-title)', wordBreak: 'break-all'
                        }}>{i3 === 3 && step === 2 ? '발급 대기' : v}</span>
                      </span>
                    ))}
                  </div>
                </div>
              ) : null}

              {/* DEMAND_DEPOSIT_04 — 불러온 계좌 목록에서 고르기 */}
              {cur.acctPick && fetching ? skeleton('사장님 명의 계좌를 불러오는 중', 4) : null}
              {cur.acctPick && !fetching ? (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                  <span style={{
                    display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                    font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
                  }}>
                    <span>조회된 계좌 {accts.length}개 · 선택 {picked.length}개</span>
                    <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)' }}>2026.08.28 14:04 조회</span>
                  </span>
                  <div style={{ display: 'flex', flexDirection: 'column' }}>
                    {accts.map((a2, k) => (
                      <button type="button" key={a2.bank + a2.no} onClick={() => toggleAcct(k)} style={{
                        all: 'unset', cursor: 'pointer', boxSizing: 'border-box',
                        display: 'flex', alignItems: 'center', gap: 12, padding: '20px 2px',
                        borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)'),
                        opacity: a2.on ? 1 : 0.45, transition: 'opacity .16s'
                      }}>
                        {checkBox(a2.on)}
                        <span style={{ flex: 1, minWidth: 0, display: 'flex', alignItems: 'center', gap: 7 }}>
                          <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>
                            {a2.bank} {a2.no}
                          </span>
                          {kindTag(a2.kind)}
                        </span>
                        <span style={{
                          font: 'var(--fw-bold) 14px/1 var(--font-num)', whiteSpace: 'nowrap',
                          color: a2.balance.startsWith('-') ? 'var(--money-out)' : 'var(--text-body)',
                          fontVariantNumeric: 'tabular-nums'
                        }}>{a2.balance}원</span>
                      </button>
                    ))}
                    <span style={{ borderTop: '1px solid var(--line)' }} />
                  </div>
                  {picked.length ? null : (
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--warn-text)' }}>
                      계좌를 하나 이상 켜주세요.
                    </span>
                  )}
                </div>
              ) : null}

              {/* 배달앱 정산 — 파일 업로드 */}
              {cur.upload ? (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
                  <input ref={fileRef} type="file" multiple accept=".xlsx,.xls,.csv"
                    onChange={e => { takeFiles(e.target.files); e.target.value = ''; }}
                    style={{ display: 'none' }} />
                  <button type="button"
                    onClick={() => fileRef.current && fileRef.current.click()}
                    onDragOver={e => { e.preventDefault(); setDrop(true); }}
                    onDragLeave={() => setDrop(false)}
                    onDrop={e => { e.preventDefault(); setDrop(false); takeFiles(e.dataTransfer.files); }}
                    style={{
                      all: 'unset', cursor: 'pointer', boxSizing: 'border-box', width: '100%',
                      display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7,
                      padding: '30px 20px', textAlign: 'center',
                      border: '1px dashed ' + (drop ? 'var(--ink-900)' : 'var(--line-strong)'),
                      background: drop ? 'var(--ivory-100)' : 'transparent',
                      transition: 'border-color .16s, background .16s'
                    }}>
                    {reading ? (
                      <span style={{ display: 'flex', alignItems: 'center', gap: 8, font: 'var(--fw-bold) 15px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>
                        <span style={{
                          width: 14, height: 14, borderRadius: 7, border: '1.5px solid var(--line-strong)',
                          borderTopColor: 'var(--ink-900)', animation: 'lfSpin .7s linear infinite'
                        }} />
                        파일을 읽는 중
                      </span>
                    ) : (
                      <span style={{ font: 'var(--fw-bold) 15px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>
                        파일을 끌어다 놓거나 눌러서 선택
                      </span>
                    )}
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                      배달의민족 · 쿠팡이츠 · 요기요 정산 내역 (xlsx · csv)
                    </span>
                  </button>

                  {files.length ? (
                    <div style={{ display: 'flex', flexDirection: 'column' }}>
                      {files.map((f, k) => (
                        <span key={f.name + k} style={{
                          display: 'flex', alignItems: 'center', gap: 12, padding: '18px 2px',
                          borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
                        }}>
                          <span style={{
                            flex: '0 0 auto', padding: '4px 8px', border: '1px solid var(--line)', whiteSpace: 'nowrap',
                            font: 'var(--fw-bold) 10px/1.4 var(--font-ui)', color: 'var(--text-body)'
                          }}>{f.app}</span>
                          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                            <span style={{
                              font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)',
                              overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap'
                            }}>{f.name}</span>
                            <span style={{ font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>
                              {f.period} · 정산 {f.rows}건
                            </span>
                          </span>
                          <span style={{
                            font: 'var(--fw-bold) 14px/1 var(--font-num)', color: 'var(--money-in)',
                            whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums'
                          }}>+{f.sum}원</span>
                          <button type="button" onClick={() => setFiles(v => v.filter((_, i3) => i3 !== k))} style={{
                            all: 'unset', cursor: 'pointer', font: 'var(--fw-regular) 11px/1 var(--font-ui)',
                            color: 'var(--text-muted)', textDecoration: 'underline'
                          }}>해제</button>
                        </span>
                      ))}
                      <span style={{ borderTop: '1px solid var(--line)' }} />
                    </div>
                  ) : (
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                      배달앱을 쓰지 않으면 올리지 않고 넘어가도 돼요.
                    </span>
                  )}
                </div>
              ) : null}

              {/* CREDIT_CARD_07 — 내 카드 목록 */}
              {cur.cardPick && fetching ? skeleton('보유 카드를 불러오는 중', 3) : null}
              {cur.cardPick && !fetching ? (
                <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                  <span style={{
                    display: 'flex', alignItems: 'center', justifyContent: 'space-between',
                    font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
                  }}>
                    <span>조회된 카드 {cards.length}장 · 선택 {pickedCards.length}장</span>
                    <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)' }}>2026.08.28 14:05 조회</span>
                  </span>
                  <div style={{ display: 'flex', flexDirection: 'column' }}>
                    {cards.map((c2, k) => (
                      <button type="button" key={c2.issuer + c2.no} onClick={() => toggleCard(k)} style={{
                        all: 'unset', cursor: 'pointer', boxSizing: 'border-box',
                        display: 'flex', alignItems: 'center', gap: 12, padding: '20px 2px',
                        borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)'),
                        opacity: c2.on ? 1 : 0.45, transition: 'opacity .16s'
                      }}>
                        <span style={{
                          width: 34, height: 22, flex: '0 0 auto', borderRadius: 3,
                          border: '1px solid ' + (c2.on ? 'var(--ink-900)' : 'var(--line-strong)'),
                          background: c2.on ? 'var(--ink-900)' : 'var(--white)',
                          display: 'flex', alignItems: 'flex-end', padding: 3, boxSizing: 'border-box'
                        }}>
                          <span style={{ width: 10, height: 6, borderRadius: 1, background: c2.on ? 'var(--white)' : 'var(--line-strong)' }} />
                        </span>
                        <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>
                          {c2.issuer} {c2.no}
                        </span>
                        <span style={{
                          width: 38, height: 22, flex: '0 0 auto', borderRadius: 'var(--radius-pill)',
                          background: c2.on ? 'var(--decision-dot)' : 'var(--line)',
                          display: 'flex', alignItems: 'center', padding: 2, boxSizing: 'border-box',
                          justifyContent: c2.on ? 'flex-end' : 'flex-start', transition: 'background .16s'
                        }}>
                          <span style={{ width: 18, height: 18, borderRadius: 9, background: 'var(--white)' }} />
                        </span>
                      </button>
                    ))}
                    <span style={{ borderTop: '1px solid var(--line)' }} />
                  </div>
                  {pickedCards.length ? null : (
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--warn-text)' }}>
                      카드 없이 시작해도 되고, 나중에 설정에서 켤 수 있어요.
                    </span>
                  )}
                </div>
              ) : null}

              <Button variant="primary" size="lg" full trailing="›"
                disabled={fetching || reading || (cur.acctPick && !picked.length)}
                onClick={() => {
                  if (fetching) return;
                  if (cur.acctPick && !picked.length) return;
                  go();
                }}>{fetching ? '불러오는 중…'
                  : reading ? '파일을 읽는 중…'
                  : cur.cardPick && !pickedCards.length ? '카드 없이 넘어가기'
                  : cur.upload && !files.length ? '배달 정산 없이 넘어가기'
                  : cur.cta}</Button>
              {step > 0 ? (
                <span style={{
                  display: 'flex', alignItems: 'center', gap: 7, paddingTop: 2,
                  font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)'
                }}>
                  <span style={{
                    width: 15, height: 15, flex: '0 0 auto', borderRadius: 8, background: 'var(--decision-dot)',
                    color: 'var(--white)', display: 'flex', alignItems: 'center', justifyContent: 'center',
                    font: 'var(--fw-bold) 9px/1 var(--font-ui)'
                  }}>✓</span>
                  {CONNECT_STEPS.slice(0, step).map(st => st.done).join(' · ')}
                </span>
              ) : null}
              {step > 0 ? (
                <button type="button" onClick={() => setStep(step - 1)} style={{
                  all: 'unset', cursor: 'pointer', alignSelf: 'center', display: 'flex', alignItems: 'center', gap: 5,
                  font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
                }}><span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)' }}>‹</span> 이전 단계</button>
              ) : null}
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 20, animation: 'lfRise .34s cubic-bezier(.2,.8,.2,1) both' }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                <span style={{ font: '700 30px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>연결이 모두 끝났어요</span>
                <span style={{ font: 'var(--fw-regular) 15px/1.75 var(--font-ui)', color: 'var(--text-muted)' }}>
                  이제 최근 6개월 거래를 읽어 반복되는 현금 흐름을 찾습니다. 30초 정도 걸려요.
                </span>
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                {[
                  ['토스 POS', prototypeWindow.SHOP.name, '주문 · 결제 내역'],
                  ['계좌 ' + picked.length + '개', lead.bank + ' ' + lead.no + ' 외 ' + Math.max(0, picked.length - 1) + '개', '잔액 · 거래내역'],
                  pickedCards.length
                    ? ['카드 ' + pickedCards.length + '장', pickedCards[0].issuer + ' ' + pickedCards[0].no + (pickedCards.length > 1 ? ' 외 ' + (pickedCards.length - 1) + '장' : ''), '결제 내역 · 주차별 청구서']
                    : ['카드 연결 안 함', '나중에 추가', '설정 → 연결 관리에서 켤 수 있어요'],
                  files.length
                    ? ['배달 정산 ' + files.length + '개 파일', files.map(f => f.app).join(' · '), '정산 입금 일정']
                    : ['배달 정산 없음', '나중에 추가', '설정에서 파일을 올릴 수 있어요']
                ].map(([t, v, note]) => (
                  <div key={t} style={{
                    display: 'flex', alignItems: 'center', gap: 12, padding: '15px 17px',
                    border: '1px solid var(--line)', borderRadius: 'var(--radius-md)'
                  }}>
                    <span style={{
                      width: 18, height: 18, flex: '0 0 auto', borderRadius: 9, background: 'var(--decision-dot)',
                      color: 'var(--white)', display: 'flex', alignItems: 'center', justifyContent: 'center',
                      font: 'var(--fw-bold) 10px/1 var(--font-ui)'
                    }}>✓</span>
                    <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 2 }}>
                      <span style={{ font: 'var(--fw-bold) 14px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>{t}</span>
                      <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span>
                    </span>
                    <span style={{ font: 'var(--fw-bold) 14px/1.4 var(--font-num)', color: 'var(--text-body)', whiteSpace: 'nowrap' }}>{v}</span>
                  </div>
                ))}
              </div>
              <Button variant="primary" size="lg" full trailing="›" onClick={onNext}>거래 확인 시작하기</Button>
            </div>
          )}

        </div>
        </span>
      </prototypeWindow.Page>
    );
  };

  prototypeWindow.SyncScreen = function SyncScreen({ onDone, autoAdvance = true }) {
    const d = prototypeWindow.LF_DATA;
    const STEPS = d.syncSteps;
    /* 단계별 총량 — 진행 숫자가 실제 작업량처럼 올라갑니다 */
    const TOTAL = [3182, 1284, 968, 412, 1284, 5];
    const [t, setT] = React.useState(0.6);
    React.useEffect(() => {
      const id = setInterval(() => setT(v => Math.min(STEPS.length, +(v + 0.112).toFixed(3))), 90);
      return () => clearInterval(id);
    }, []);
    React.useEffect(() => {
      if (!autoAdvance || t < STEPS.length || !onDone) return;
      const id = setTimeout(onDone, 600);
      return () => clearTimeout(id);
    }, [t >= STEPS.length, autoAdvance]);
    const finished = t >= STEPS.length;
    const cur = finished ? STEPS.length : Math.min(STEPS.length - 1, Math.floor(t));
    const frac = t - Math.floor(t);
    const pct = Math.round((t / STEPS.length) * 100);
    const left = Math.max(1, Math.round((STEPS.length - t) * 6));

    return (
      <prototypeWindow.Page align="center" justify="center" gap={0} header={<prototypeWindow.OnboardHeader />}>
        <div style={{ width: 560, display: 'flex', flexDirection: 'column', gap: 30 }}>

          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8 }}>
            <h1 style={{ margin: 0, font: '700 30px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>
              가게 정보를 불러오고 있어요!
            </h1>
            <p style={{ margin: 0, font: '400 15px/1.75 var(--font-ui)', color: 'var(--text-muted)', textAlign: 'center' }}>
              최근 1년간의 거래정보를 읽어 반복되는 현금 흐름을 찾고 있어요.
            </p>
          </div>

          {/* 전체 진행 */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            <span style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
              <span style={{ flex: 1, font: 'var(--fw-bold) 13px/1 var(--font-ui)', color: 'var(--text-body)' }}>
                {finished ? '분석 완료' : (cur + 1) + '단계 / ' + STEPS.length + '단계'}
              </span>
              <span style={{ font: 'var(--fw-bold) 13px/1 var(--font-num)', color: 'var(--text-muted)', fontVariantNumeric: 'tabular-nums' }}>
                {finished ? '100% · 곧 이동합니다' : pct + '% · 약 ' + left + '초 남음'}
              </span>
            </span>
            <span style={{ position: 'relative', display: 'block', height: 3, background: 'var(--line)', overflow: 'hidden' }}>
              <span style={{
                position: 'absolute', inset: 0, width: pct + '%', background: 'var(--ink-900)',
                transition: 'width .5s cubic-bezier(.4,0,.2,1)'
              }} />
            </span>
          </div>

          {/* 단계 목록 */}
          <div style={{ display: 'flex', flexDirection: 'column' }}>
            {STEPS.map((st, k) => {
              const done = k < cur, active = k === cur;
              const count = done ? TOTAL[k] : active ? Math.max(1, Math.round(TOTAL[k] * frac)) : 0;
              return (
                <div key={st.title} style={{
                  display: 'flex', gap: 13, padding: '13px 0',
                  borderTop: k ? '1px solid var(--line-soft)' : 'none',
                  opacity: done ? 0.55 : 1,
                  transition: 'opacity .5s'
                }}>
                  <span style={{ width: 22, flex: '0 0 auto', display: 'flex', flexDirection: 'column', alignItems: 'center', paddingTop: 1 }}>
                    {done ? (
                      <span style={{
                        width: 20, height: 20, borderRadius: 10, background: 'var(--decision-dot)', color: 'var(--white)',
                        display: 'flex', alignItems: 'center', justifyContent: 'center', font: 'var(--fw-bold) 11px/1 var(--font-ui)'
                      }}>✓</span>
                    ) : active ? (
                      <span style={{
                        width: 20, height: 20, borderRadius: 10, boxSizing: 'border-box',
                        border: '2px solid var(--line)', borderTopColor: 'var(--ink-900)',
                        animation: 'lfSpin .8s linear infinite'
                      }} />
                    ) : (
                      <span style={{
                        width: 20, height: 20, borderRadius: 10, boxSizing: 'border-box',
                        border: '1px solid var(--line)'
                      }} />
                    )}
                  </span>

                  <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 4 }}>
                    <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
                      <span style={{
                        flex: 1, font: 'var(--fw-bold) 15px/1.4 var(--font-ui)',
                        color: active || done ? 'var(--text-title)' : 'var(--text-muted)'
                      }}>{st.title}</span>
                      {done || active ? (
                        <span style={{
                          font: 'var(--fw-bold) 13px/1.4 var(--font-num)', color: 'var(--text-body)',
                          fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap'
                        }}>{count.toLocaleString()}{st.unit === '패턴' ? '건' : '건'}</span>
                      ) : null}
                    </span>
                    <span style={{
                      font: 'var(--fw-regular) 13px/1.6 var(--font-ui)',
                      color: 'var(--text-muted)'
                    }}>{st.caption}</span>
                    {active ? (
                      <span style={{ position: 'relative', display: 'block', height: 2, marginTop: 3, background: 'var(--line-soft)', overflow: 'hidden' }}>
                        <span style={{
                          position: 'absolute', top: 0, left: 0, height: '100%', width: '40%',
                          background: 'var(--ink-900)', animation: 'lfBar 1.1s ease-in-out infinite'
                        }} />
                      </span>
                    ) : null}
                  </span>
                </div>
              );
            })}
          </div>

          <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)', textAlign: 'center' }}>
            거래 원본은 앞서가게 안에만 보관하고, AI에게는 계좌번호 없이 요약만 전달해요.
          </span>
        </div>
      </prototypeWindow.Page>
    );
  };

  prototypeWindow.Pie = function Pie({ parts, size = 190 }) {
    let acc = 0;
    const stops = parts.map(p => {
      const from = acc; acc += p.pct;
      return p.color + ' ' + from + '% ' + acc + '%';
    }).join(', ');
    return <div style={{ width: size, height: size, borderRadius: '50%', background: 'conic-gradient(' + stops + ')' }} />;
  };

  prototypeWindow.Donut = function Donut({ parts, size = 150, thickness = 30, center, sub, centerColor }) {
    let acc = 0;
    const stops = parts.map(p => {
      const from = acc; acc += p.pct;
      return p.color + ' ' + from + '% ' + acc + '%';
    }).join(', ');
    return (
      <div style={{ width: size, height: size, borderRadius: '50%', background: 'conic-gradient(' + stops + ')', display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        <div style={{
          width: size - thickness * 2, height: size - thickness * 2, borderRadius: '50%', background: 'var(--white)',
          display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', gap: 2
        }}>
          <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.1 var(--font-num)', color: centerColor || 'var(--text-title)' }}>{center}</span>
          {sub ? <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: centerColor || 'var(--text-muted)' }}>{sub}</span> : null}
        </div>
      </div>
    );
  };

  prototypeWindow.ClassifyModal = function ClassifyModal({ onClose, txn }) {
    const { Modal } = prototypeWindow.DS;
    const base = prototypeWindow.LF_DATA.classify;
    const c = { ...base, ...(txn && typeof txn === 'object' ? txn : null) };
    const isOut = !String(c.recent).trim().startsWith('+');
    const opts = isOut ? c.outOptions : c.inOptions;
    const [pick, setPick] = React.useState(opts[0][0]);
    const [custom, setCustom] = React.useState('');
    const own = pick === '직접 입력';
    return (
      <Modal width={620} onClose={onClose} title="거래 내역을 확인하고 분류해주세요"
        footer={<span style={{ display: 'flex', gap: 8, width: '100%' }}>
          <Button variant="secondary" size="lg" full onClick={onClose}>이번 거래만 변경</Button>
          <Button variant="primary" size="lg" full onClick={onClose}>모두 변경</Button>
        </span>}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
            정확한 분류는 더 정확한 분석과 미래 계획에 도움이 됩니다.
          </span>
          <></>
          <div style={{ width: '100%', display: 'flex', flexDirection: 'column', gap: 10 }}>
            <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>다음 거래처를 어떻게 분류할까요?</span>
            <div style={{
              display: 'flex', alignItems: 'center', gap: 10, padding: '12px 13px',
              border: '1px solid var(--line)', borderRadius: 'var(--radius-md)', background: 'var(--white)'
            }}>
              {prototypeWindow.pxIcon(isOut ? 'loan' : 'settlement')}
              <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-bold) var(--fs-h4)/1.4 var(--font-ui)', color: 'var(--text-title)' }}>
                {c.merchant}<br /><span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{c.sub}</span>
              </span>
              <span style={{ textAlign: 'right' }}>
                <span style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>가장 최근 거래<br /></span>
                <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.4 var(--font-num)', color: isOut ? 'var(--money-out)' : 'var(--money-in)' }}>{c.recent}</span>
                <span style={{ display: 'block', font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{c.recentWhen}</span>
              </span>
            </div>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
              {isOut ? '나가는 돈 분류' : '들어오는 돈 분류'}
            </span>
            <div style={{ display: 'flex', gap: 8 }}>
              {opts.map(([label, icon]) => {
                const on = pick === label;
                return (
                  <button type="button" key={label} onClick={() => setPick(label)} style={{
                    all: 'unset', cursor: 'pointer', flex: 1, textAlign: 'center', padding: '10px 6px',
                    borderRadius: 'var(--radius-md)', background: on ? 'var(--blue-50)' : 'var(--white)',
                    border: (on ? 2 : 1) + 'px solid ' + (on ? 'var(--blue-500)' : 'var(--line)'),
                    display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 5,
                    font: 'var(--fw-bold) var(--fs-xs)/1.2 var(--font-ui)', color: on ? 'var(--blue-600)' : 'var(--text-body)'
                  }}>{prototypeWindow.pxIcon(icon, 14)}{label}</button>
                );
              })}
              <button type="button" onClick={() => setPick('직접 입력')} style={{
                all: 'unset', cursor: 'pointer', flex: 1, textAlign: 'center', padding: '10px 6px',
                borderRadius: 'var(--radius-md)', background: own ? 'var(--blue-50)' : 'var(--white)',
                border: (own ? 2 : 1) + 'px solid ' + (own ? 'var(--blue-500)' : 'var(--line)'),
                display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 5,
                font: 'var(--fw-bold) var(--fs-xs)/1.2 var(--font-ui)', color: own ? 'var(--blue-600)' : 'var(--text-body)'
              }}><span style={{ font: 'var(--fw-bold) 13px/1 var(--font-ui)' }}>+</span>직접 입력</button>
            </div>
            {own ? (
              <input type="text" value={custom} onChange={e => setCustom(e.target.value)}
                placeholder="예: 배달 수수료, 세무 기장료"
                style={{
                  all: 'unset', boxSizing: 'border-box', width: '100%', padding: '11px 2px',
                  borderBottom: '1.5px solid var(--ink-900)',
                  font: 'var(--fw-regular) var(--fs-body)/1.4 var(--font-ui)', color: 'var(--text-title)'
                }} />
            ) : null}
          </div>
        </div>
      </Modal>
    );
  };

  /* 13 분석 요약 · 14 거래 확인 — 두 화면으로 나눴습니다 */
  prototypeWindow.TwinReport = function TwinReport({ stage = 'summary', onDash, onReview, onBack, onClassify }) {
    const d = prototypeWindow.LF_DATA;
    const [open, setOpen] = React.useState(null);
    const unclassified = d.txnUnclassified.length;

    /* 처음 들어오면 숫자와 막대가 차오릅니다 */
    const [grow, setGrow] = React.useState(0);
    React.useEffect(() => {
      if (stage !== 'summary') return;
      let raf, t0;
      const dur = 1100;
      const tick = now => {
        if (!t0) t0 = now;
        const p = Math.min(1, (now - t0) / dur);
        setGrow(1 - Math.pow(1 - p, 3));
        if (p < 1) raf = requestAnimationFrame(tick);
      };
      raf = requestAnimationFrame(tick);
      return () => cancelAnimationFrame(raf);
    }, [stage]);
    const won = n => Math.round(n * grow).toLocaleString() + '원';

    const Head = ({ title, sub, right }) => (
      <div style={{ display: 'flex', alignItems: 'flex-end', gap: 12 }}>
        <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
          <span style={{ font: '700 24px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>{title}</span>
          {sub ? <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>{sub}</span> : null}
        </span>
        {right}
      </div>
    );

    /* ── 13. 분석 요약 ── */
    if (stage === 'summary') {
      const max = Math.max(...d.txnCategories.map(x => x.pct));
      return (
        <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 30 }}>
          <Head title="가게 정보 불러오기 완료"
            sub="1년치 거래 4,466건을 읽고 반복되는 흐름 801건을 찾았어요. 먼저 돈이 어떻게 흐르는지 보여드릴게요."
/>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 0, borderTop: '1px solid var(--line)', borderBottom: '1px solid var(--line)' }}>
            {[
              ['월평균 들어오는 돈', won(15300000), 'in'],
              ['월평균 나가는 돈', won(8330000), 'out'],
              ['월평균 남는 돈', won(6970000), 'net']
            ].map(([k, v, tone], idx) => (
              <div key={k} style={{
                display: 'flex', flexDirection: 'column', gap: 6, padding: '20px 22px',
                borderLeft: idx ? '1px solid var(--line-soft)' : 'none'
              }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                <span style={{
                  font: '700 26px/1.2 var(--font-num)', letterSpacing: '-.02em', fontVariantNumeric: 'tabular-nums',
                  color: tone === 'in' ? 'var(--money-in)' : tone === 'out' ? 'var(--money-out)' : 'var(--text-title)'
                }}>{v}</span>
              </div>
            ))}
          </div>

          <div style={{ display: 'grid', gridTemplateColumns: '1.4fr 1fr', gap: 40, alignItems: 'start' }}>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
              <span style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
                <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>돈은 어디에 쓰이나요</span>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>나가는 돈 8,330,000원을 카테고리로 나눈 월평균이에요.</span>
              </span>
              <div style={{ display: 'flex', alignItems: 'flex-end', gap: 14, height: 210, paddingTop: 4 }}>
                {d.txnCategories.map((c, k) => {
                  const g = Math.max(0, Math.min(1, grow * 1.15 - k * 0.03));
                  const h = Math.max(2, Math.round((c.pct / max) * 140 * g));
                  const lead = k === 0;
                  return (
                    <div key={c.label} style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8 }}>
                      <span style={{ font: 'var(--fw-bold) 13px/1 var(--font-num)', color: lead ? 'var(--text-title)' : 'var(--text-muted)', fontVariantNumeric: 'tabular-nums' }}>{Math.round(c.pct * g)}%</span>
                      <span style={{ width: '100%', height: h, background: lead ? 'var(--ink-900)' : 'var(--ink-300)' }} />
                      <span style={{ font: 'var(--fw-bold) 12px/1.3 var(--font-ui)', color: 'var(--text-body)', whiteSpace: 'nowrap' }}>{c.label}</span>
                      <span style={{ font: 'var(--fw-regular) 11px/1.3 var(--font-num)', color: 'var(--text-muted)', whiteSpace: 'nowrap', fontVariantNumeric: 'tabular-nums' }}>
                        {(parseInt(c.amount.replace(/[^0-9]/g, ''), 10) / 10000).toLocaleString()}만
                      </span>
                    </div>
                  );
                })}
              </div>
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                {[
                  ['가장 큰 지출', '식자재 3,200,000원', '매출의 20.9%'],
                  ['반복으로 잡힌 항목', '8개', '반복 거래 801건 중 798건'],
                  ['분석 기간', '최근 1년', '2024.09.01 ~ 2025.08.24']
                ].map(([k, v, note]) => (
                  <div key={k} style={{ display: 'flex', alignItems: 'baseline', gap: 10, padding: '10px 0', borderTop: '1px solid var(--line-soft)' }}>
                    <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 2 }}>
                      <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{k}</span>
                      <span style={{ font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span>
                    </span>
                    <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', color: 'var(--text-title)', whiteSpace: 'nowrap' }}>{v}</span>
                  </div>
                ))}
              </div>

              <div style={{
                display: 'flex', flexDirection: 'column', gap: 12, padding: '18px 20px',
                border: '1px solid var(--line-strong)'
              }}>
                <span style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                  <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                    <span style={{ width: 5, height: 5, borderRadius: 3, background: 'var(--brand)', flex: '0 0 auto' }} />
                    <span style={{ font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>확인할 거래 {unclassified}건</span>
                  </span>
                  <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                    AI가 확신하지 못한 거래가 있어요. 지금 알려주면 예측이 더 정확해져요.
                  </span>
                </span>
                <Button variant="primary" size="lg" full trailing="›" onClick={onReview}>거래 확인하러 가기</Button>
              </div>
            </div>
          </div>
        </div>
      );
    }

    /* ── 14. 거래 확인 ── */
    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 26 }}>
        <Head title="분류한 거래 확인하기"
          sub="AI가 같은 성격끼리 분류했어요. 틀린 게 있으면 지금 고쳐주세요."
          right={<span style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <Button variant="secondary" size="lg" onClick={onBack}>‹ 뒤로가기</Button>
            <Button variant="primary" size="lg" trailing="›" onClick={onDash}>대시보드로 가기</Button>
          </span>} />

        {unclassified ? (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10, padding: '18px 20px', border: '1px solid var(--line-strong)' }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <span style={{ font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>먼저 확인해주세요</span>
              <span style={{
                padding: '3px 7px', border: '1px solid var(--brand)',
                font: 'var(--fw-bold) 11px/1 var(--font-num)', color: 'var(--brand)'
              }}>{unclassified}</span>
            </span>
            <div style={{ display: 'flex', flexDirection: 'column' }}>
              {d.txnUnclassified.map((t, k) => (
                <div key={t.id} style={{
                  display: 'flex', alignItems: 'center', gap: 12, padding: '11px 0',
                  borderTop: k ? '1px solid var(--line-soft)' : 'none'
                }}>
                  <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 2 }}>
                    <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{t.label}</span>
                    <span style={{ font: 'var(--fw-regular) 11px/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{t.when} · 계좌</span>
                  </span>
                  <span style={{ font: 'var(--fw-bold) 14px/1 var(--font-num)', color: t.amount.startsWith('+') ? 'var(--money-in)' : 'var(--money-out)', fontVariantNumeric: 'tabular-nums' }}>{t.amount}</span>
                  <Button size="sm" variant="secondary" onClick={() => onClassify({ merchant: t.label, sub: t.when + ' · 계좌', recent: t.amount, recentWhen: t.when })}>분류하기</Button>
                </div>
              ))}
            </div>
          </div>
        ) : null}

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 36, alignItems: 'start' }}>
          {[['들어오는 돈', '+'], ['나가는 돈', '-']].map(([groupName, sign]) => {
            const list = d.txnClassified.filter(t => t.amount.startsWith('+') === (sign === '+'));
            return (
              <div key={groupName} style={{ display: 'flex', flexDirection: 'column' }}>
                <span style={{
                  display: 'flex', alignItems: 'baseline', gap: 7, paddingBottom: 8,
                  font: 'var(--fw-bold) 12px/1 var(--font-ui)',
                  color: sign === '+' ? 'var(--money-in)' : 'var(--money-out)', letterSpacing: '.04em'
                }}>
                  {groupName}
                  <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-num)', color: 'var(--text-muted)' }}>{list.length}</span>
                </span>
                {list.map((t, k) => {
                  const on = open === t.id;
                  return (
                    <div key={t.id} style={{ borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)') }}>
                      <button type="button" onClick={() => setOpen(on ? null : t.id)} style={{
                        all: 'unset', cursor: 'pointer', width: '100%', boxSizing: 'border-box',
                        display: 'flex', alignItems: 'center', gap: 12, padding: '12px 2px'
                      }}>
                        <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                          <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{t.label}</span>
                          <span style={{ font: 'var(--fw-regular) 11px/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{t.when} · {t.n}건 · {t.src}</span>
                        </span>
                        <span style={{
                          font: 'var(--fw-bold) 15px/1.2 var(--font-num)', fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap',
                          color: on ? (t.amount.startsWith('+') ? 'var(--money-in)' : 'var(--money-out)') : 'var(--text-title)', transition: 'color .2s'
                        }}>{t.amount}</span>
                        <span style={{
                          width: 12, textAlign: 'center', font: 'var(--fw-bold) 10px/1 var(--font-ui)', color: 'var(--text-muted)',
                          transform: on ? 'rotate(180deg)' : 'none', transition: 'transform .2s'
                        }}>⌄</span>
                      </button>
                      {on ? (
                        <div style={{ display: 'flex', flexDirection: 'column', padding: '0 0 14px', animation: 'lfCollapse .22s cubic-bezier(.2,.8,.2,1) both' }}>
                          {(t.rows || []).map(([date, name, amt]) => (
                            <div key={date + name} style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '8px 0 8px 14px' }}>
                              <span style={{ width: 38, font: 'var(--fw-regular) 11px/1 var(--font-num)', color: 'var(--text-muted)' }}>{date}</span>
                              <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-regular) 12px/1.4 var(--font-ui)', color: 'var(--text-body)' }}>{name}</span>
                              <span style={{ font: 'var(--fw-regular) 12px/1 var(--font-num)', color: 'var(--text-body)', fontVariantNumeric: 'tabular-nums' }}>{amt}</span>
                              <button type="button" onClick={() => onClassify({ merchant: name, sub: t.label + ' · ' + t.src, recent: amt, recentWhen: date })} style={{
                                all: 'unset', cursor: 'pointer', font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)', textDecoration: 'underline'
                              }}>수정</button>
                            </div>
                          ))}
                          <button type="button" onClick={() => onClassify({ merchant: t.label, sub: t.when + ' · ' + t.src, recent: t.amount, recentWhen: t.when })} style={{
                            all: 'unset', cursor: 'pointer', padding: '6px 0 0 14px',
                            font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--brand)'
                          }}>{t.n}건 모두 보기 ›</button>
                        </div>
                      ) : null}
                    </div>
                  );
                })}
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </div>
            );
          })}
        </div>
      </div>
    );
  };

})();

