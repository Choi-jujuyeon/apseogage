// @ts-nocheck -- faithful controller migration; public component boundary is TypeScript.
/* eslint-disable */
import React from 'react'
import '@/entities/model/prototype-data'
import '@/pages'
import { DS, prototypeWindow } from '@/shared/lib/prototype-runtime'

  const SCREENS = [
    ['intro', '인트로'],
    ['login', '로그인'],
    ['signup', '회원가입'],
    ['reset', '비밀번호 찾기'],
    ['reset-sent', '재설정 메일 발송'],
    ['reset-new', '새 비밀번호 설정'],
    ['guide', '연결 안내'],
    ['connect', '가게 연결 · 시작'],
    ['connect-toss', '가게 연결 · 설치 확인'],
    ['connect-fin', '가게 연결 · 금융망 계정'],
    ['connect-bank', '가게 연결 · 계좌 고르기'],
    ['connect-card', '가게 연결 · 카드 고르기'],
    ['connect-delivery', '가게 연결 · 배달 정산'],
    ['connect-done', '가게 연결 · 완료'],
    ['sync', '데이터 분석'],
    ['twin', '분석 요약'],
    ['twin-review', '거래 확인'],
    ['first', '첫 대시보드'],
    ['first-flow', '내 가게 진단 · 돈 흐름'],
    ['first-anomaly', '내 가게 진단 · 평소와 다른 점'],
    ['month-detail', '이번 달 거래 내역'],
    ['sim-intro', '시뮬레이션 인트로'],
    ['sim-pick', '카드 고르기'],
    ['sim-when', '기간 정하기'],
    ['sim-type', '유형 정하기'],
    ['sim-place', '카드 배치하기'],
    ['sim-result', '시뮬레이션 결과 · 새 흐름'],
    ['sim-empty', '결과 분석 · 아직 없음'],
    ['saved', '시뮬레이션 히스토리'],
    ['aichat', 'AI에게 물어보기'],
    ['ai', 'AI 입력'],
    ['ask', 'AI 되묻기'],
    ['dash-plan', '시뮬레이션 대시보드 · 계획 있음'],
    ['mypage', '마이페이지']
  ];

  /* One screen instance with its own local state — usable standalone or as a canvas frame */
  function ScreenView({ view, onGo, live = true }) {
    const [step, setStep] = React.useState(0);
    const [modal, setModal] = React.useState(false);
    const [leave, setLeave] = React.useState(null);
    const [drafts, setDrafts] = React.useState([]);
    /* 목표로 저장한 계획들 — 시뮬레이션 히스토리에 쌓입니다 */
    const [savedPlans, setSavedPlans] = React.useState([]);
    const [activePlan, setActivePlan] = React.useState(prototypeWindow.ACTIVE_PLAN);
    const savePlan = () => {
      /* 리포트가 쓰는 기본값과 같게 맞춥니다 */
      const names = picked && picked.length
        ? picked
        : ['가격 인상', '광고비 집행', '신메뉴 출시', '대출 상환', '직원 채용', '커피머신 구매'];
      const cards = names.map((n, k) => {
        const sp = (spans && spans[n]) || [2 + (k % 6), 3 + (k % 6)];
        const p = plans && plans[n];
        const len = prototypeWindow.simRunLen ? prototypeWindow.simRunLen(spans, plans, n) : sp[1] - sp[0] + 1;
        const offs = [0];
        return [n, sp[0], sp[1], len, offs];
      });
      const st = prototypeWindow.simPlanStats(cards) || { low: 0, lowM: 0, end: 0 };
      const M2 = prototypeWindow.SIM_MONTHS;
      const name = cards.map(c => M2[c[1]] + ' ' + c[0]).slice(0, 2).join(' + ');
      const plan = {
        name, what: cards.map(c => c[0]).join(' · ') + '을 이 순서로 해봐요',
        season: '2026 하반기', type: simType, state: 'ACTIVE',
        savedLow: st.low, nowLow: st.low, lowM: st.lowM, end: st.end,
        saved: '방금', re: '방금', cards, done: 0,
        why: '방금 저장한 계획이에요. 새 거래가 들어오면 매일 다시 계산해드려요.'
      };
      setSavedPlans(v => [plan, ...v.filter(p => p.name !== name)]);
      setActivePlan(name);
      setApplied(name);
      setView('saved');
    };
    const [picked, setPicked] = React.useState(null);
    const [spans, setSpans] = React.useState(null);
    const [autos, setAutos] = React.useState(null);
    const [plans, setPlans] = React.useState(null);
    const [simType, setSimType] = React.useState('지키기형');
    const [keepPct, setKeepPct] = React.useState(30);
    const [simRip, setSimRip] = React.useState(null);
    const LETTERS2 = ['A', 'B', 'C', 'D', 'E', 'F'];
    const saveDraft = () => setDrafts(list => {
      const id = LETTERS2[list.length + 1] || 'F';
      if (list.some(t => t.id === id)) return list;
      return [...list, { id, name: id + '안', note: '임시저장한 편집 내용', when: '방금 전' }];
    });
    const [classify, setClassify] = React.useState(null);
    const [applied, setApplied] = React.useState(null);
    const [strategy, setStrategy] = React.useState('균형형');
    const [locked, setLocked] = React.useState(['hire', 'machine']);
    const bubbles = [
      <>18가지 미래를<br />유형별로 정리했어요!</>,
      <>카드를 옮기면 아래 그래프가<br />바로 바뀌어요. 느낌을<br />먼저 봐요!</>,
      <>시뮬레이션이 완료됐어요!<br />결과를 확인하고, 더 나은<br />미래를 선택해봐요!</>
    ];
    const setView = onGo;
    const go = onGo;
    const NAV_OF = {
      first: 'diagnose', 'first-flow': 'diagnose', 'first-anomaly': 'diagnose',
      'month-detail': 'diagnose', anomaly: 'diagnose',
      'sim-intro': 'sim', 'sim-pick': 'sim', 'sim-when': 'sim', 'sim-type': 'sim', 'sim-place': 'sim', 'sim-result': 'sim', ai: 'sim', ask: 'sim',
      saved: 'sim', 'dash-plan': 'sim', 'sim-empty': 'sim', aichat: 'ai'
    };
    const SIM_SUB = {
      'dash-plan': 'run', 'sim-intro': 'run', 'sim-pick': 'run', 'sim-when': 'run', 'sim-type': 'run', 'sim-place': 'run', 'sim-result': 'result',
      ai: 'run', ask: 'run', saved: 'saved', 'sim-empty': 'result'
    };
    const ran = !!(picked && picked.length && spans);
    const SUB_HOME = { run: ran ? 'dash-plan' : 'sim-intro', result: ran ? 'sim-result' : 'sim-empty', saved: 'saved' };
    const isSim = NAV_OF[view] === 'sim';
    const nav = {
      onAlerts: () => setView('first-anomaly'),
      onMypage: () => setView('mypage'),
      nav: NAV_OF[view],
      onNav: k => setView(k === 'diagnose' ? 'first' : k === 'sim' ? (ran ? 'dash-plan' : 'sim-intro') : 'aichat'),
      subnav: isSim ? [['시뮬레이션 돌려보기', 'run'], ['결과 분석', 'result'], ['시뮬레이션 히스토리', 'saved', (savedPlans.length > 0 || applied) ? savedPlans.length + 4 : 0]] : null,
      subValue: isSim ? SIM_SUB[view] : null,
      onSub: k => setView(SUB_HOME[k])
    };

    /* full-bleed screens without the app chrome */
    /* 연결 이력이 없는 계정이면 연결 안내로, 있으면 대시보드로 */
    if (view === 'intro') return <prototypeWindow.IntroScreen onNext={() => setView('login')} />;
    if (view === 'login') return <prototypeWindow.LoginScreen onNext={() => setView('guide')} onSignup={() => setView('signup')} onReset={() => setView('reset')} />;
    if (view === 'reset') return <prototypeWindow.ResetScreen stage="ask" onStage={k => setView('reset-' + k)} onClose={() => setView('login')} />;
    if (view === 'reset-sent') return <prototypeWindow.ResetScreen stage="sent" onStage={k => setView('reset-' + k)} onClose={() => setView('login')} />;
    if (view === 'reset-new') return <prototypeWindow.ResetScreen stage="new" onStage={k => setView('reset-' + k)} onClose={() => setView('login')} />;
    if (view === 'signup') return <prototypeWindow.SignupScreen onNext={() => setView('guide')} onLogin={() => setView('login')} />;
    if (view === 'guide') return <prototypeWindow.ConnectIntro onNext={() => setView('connect')} onSkip={() => setView('connect')} />;
    if (view === 'connect') return <prototypeWindow.ConnectScreen onNext={() => setView('sync')} />;
    if (view === 'connect-toss') return <prototypeWindow.ConnectScreen stage="toss" onNext={() => setView('sync')} />;
    if (view === 'connect-fin') return <prototypeWindow.ConnectScreen stage="fin" onNext={() => setView('sync')} />;
    if (view === 'connect-bank') return <prototypeWindow.ConnectScreen stage="bank" onNext={() => setView('sync')} />;
    if (view === 'connect-card') return <prototypeWindow.ConnectScreen stage="card" onNext={() => setView('sync')} />;
    if (view === 'connect-delivery') return <prototypeWindow.ConnectScreen stage="delivery" onNext={() => setView('sync')} />;
    if (view === 'connect-done') return <prototypeWindow.ConnectScreen stage="done" onNext={() => setView('sync')} />;
    if (view === 'sync') return <prototypeWindow.SyncScreen autoAdvance={live} onDone={() => setView('twin')} />;
    if (view === 'mypage') return <prototypeWindow.MyPage onBack={() => setView('first')} onAlerts={() => setView('first-anomaly')} />;

    const BARE = {
      twin: {
        account: false,
        render: () => <prototypeWindow.TwinReport stage="summary" onDash={() => setView('first')} onReview={() => setView('twin-review')} onClassify={setClassify} />
      },
      'twin-review': {
        account: false,
        render: () => <prototypeWindow.TwinReport stage="review" onDash={() => setView('first')} onBack={() => setView('twin')} onClassify={setClassify} />
      },
      'month-detail': {
        nav: 'diagnose',
        render: () => <prototypeWindow.MonthDetail onBack={() => setView('first-flow')} onGoTab={t => setView(t === '돈 흐름' ? 'first-flow' : t === '평소와 다른 점' ? 'first-anomaly' : 'first')} onClassify={setClassify} />
      },
      first: {
        render: () => <prototypeWindow.FirstDashboard onCreate={() => setView('ai')} onDetail={() => setView('month-detail')} />
      },
      'first-flow': {
        nav: 'diagnose',
        render: () => <prototypeWindow.FirstDashboard tab="돈 흐름" onCreate={() => setView('ai')} onDetail={() => setView('month-detail')} />
      },
      'first-anomaly': {
        nav: 'diagnose',
        render: () => <prototypeWindow.FirstDashboard tab="평소와 다른 점" onCreate={() => setView('ai')} onDetail={() => setView('month-detail')} />
      },
      'dash-plan': {
        render: () => <prototypeWindow.Dashboard applied={prototypeWindow.ACTIVE_PLAN} onCreate={() => setView('sim-intro')}
          onScenario={() => {
            /* 지금 실행 중인 시나리오의 카드와 기간을 그대로 불러옵니다 */
            const cards = prototypeWindow.ACTIVE_PLAN_CARDS || [];
            setPicked(cards.map(c => c[0]));
            setSpans(Object.fromEntries(cards.map(c => [c[0], [c[1], c[2]]])));
            setSimType('지키기형');
            setView('sim-place');
          }} />
      },
      'sim-intro': {
        render: () => <prototypeWindow.SimIntro onNext={() => setView('sim-pick')} onSkip={() => setView('sim-pick')} />
      },
      'sim-pick': {
        render: () => <prototypeWindow.SimPick onNext={p => { setPicked(p); setView('sim-when'); }} onBack={() => setView('sim-intro')} />
      },
      'sim-when': {
        render: () => <prototypeWindow.SimWhen picked={picked} spans={spans}
          onNext={(sp, au, pl) => { setSpans(sp); setAutos(au); setPlans(pl); setView('sim-type'); }}
          onBack={() => setView('sim-pick')} />
      },
      'sim-type': {
        render: () => <prototypeWindow.SimType value={simType} pct={keepPct}
          onNext={(t, p) => { setSimType(t); setKeepPct(p); setView('sim-place'); }}
          onBack={() => setView('sim-when')} />
      },
      'sim-place': {
        render: () => <prototypeWindow.SimPlace key={JSON.stringify(spans)} picked={picked} spans={spans} plans={plans} autos={autos} type={simType} pct={keepPct} onType={setSimType} onRipples={setSimRip}
          onNext={() => setView('sim-result')} onBack={() => setView('sim-type')} />
      },
      'sim-empty': {
        render: () => (
          <div style={{
            flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column',
            alignItems: 'center', justifyContent: 'center', gap: 14, paddingBottom: 70
          }}>
            <span style={{
              width: 46, height: 46, display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
              border: '1.5px solid var(--line-strong)', color: 'var(--ink-300)'
            }}>{prototypeWindow.lineIcon('chart', 22)}</span>
            <span style={{ font: '700 22px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>아직 분석할 결과가 없어요</span>
            <span style={{
              width: 460, textAlign: 'center', textWrap: 'pretty',
              font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-muted)'
            }}>
              하고 싶은 일을 카드로 골라 시뮬레이션을 한 번 돌리면, 앞으로 1년이 어떻게 흘러가는지 여기서 분석해드려요.
            </span>
            <span style={{ paddingTop: 6 }}>
              <DS.Button variant="primary" size="lg" trailing="›" onClick={() => setView('sim-intro')}>시뮬레이션 돌려보기</DS.Button>
            </span>
          </div>
        )
      },
      'sim-result': {
        render: () => (
          <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 26 }}>
            <prototypeWindow.SimStepBar at={4} />
            <prototypeWindow.SimReport type={simType} pct={keepPct} ripples={simRip} picked={picked} spans={spans} plans={plans}
              onEdit={() => setView('sim-place')}
              onSave={savePlan} />
          </div>
        )
      },
      ai: {
        bubble: <>말로만 알려주세요.<br />제가 카드로 정리할게요!</>,
        render: () => <prototypeWindow.AiCompose onNext={() => setView('ask')} />
      },
      ask: {
        bubble: <>딱 하나만 더<br />여쭤볼게요!</>,
        render: () => <prototypeWindow.AiCompose onNext={() => setView('sim-pick')} />
      },
      saved: {
        render: () => <prototypeWindow.SavedPlans hasRun={savedPlans.length > 0 || !!applied} drafts={drafts} extra={savedPlans} active={activePlan} onActive={n => { setActivePlan(n); setApplied(n); }} onOpen={() => setView('sim-result')} onNew={() => setView('sim-intro')}
          onEdit={p => {
            if (p && p.cards) {
              setPicked(p.cards.map(c => c[0]));
              setSpans(Object.fromEntries(p.cards.map(c => [c[0], [c[1], c[2]]])));
              if (p.type && p.type !== '—') setSimType(p.type);
            }
            setView('sim-place');
          }} />
      },
      aichat: {
        render: () => <prototypeWindow.AiChat />
      }
    };
    if (BARE[view]) {
      return (<>
        <prototypeWindow.Shell steps={false} kpis={BARE[view].kpis} account={BARE[view].account !== false} {...nav}>{BARE[view].render()}</prototypeWindow.Shell>
        {view === 'ask' ? (
          <DS.Modal width={720} title="딱 하나만 더 여쭤볼게요" onClose={() => setView('sim-pick')}>
            <prototypeWindow.AiAsk onAnswer={() => setView('sim-pick')} onBack={() => setView('ai')} />
          </DS.Modal>
        ) : null}
        {classify ? <prototypeWindow.ClassifyModal txn={classify} onClose={() => setClassify(false)} /> : null}
      </>);
    }

    /* 목록에 없는 주소로 들어오면 첫 대시보드로 */
    return <prototypeWindow.Shell steps={false} {...nav}><prototypeWindow.FirstDashboard onCreate={() => setView('sim-intro')} onDetail={() => setView('month-detail')} /></prototypeWindow.Shell>;
  }

  /* ── 실제 웹앱 — 한 화면씩 이동합니다 ─────────────────────── */
  export function PrototypeV7App() {
    /* 좁은 창에서는 화면 전체를 비례 축소해 잘리지 않게 해요 */
    const [scale, setScale] = React.useState(1);
    React.useEffect(() => {
      const fit = () => {
        const w = document.documentElement.clientWidth;
        const sc = w >= 1280 ? 1 : Math.max(0.5, w / 1280);
        setScale(sc);
        /* zoom 좌표계에서도 창 전체 높이를 쓰도록 보정 */
        document.documentElement.style.setProperty('--app-h', Math.round(document.documentElement.clientHeight / sc) + 'px');
      };
      fit();
      prototypeWindow.addEventListener('resize', fit);
      return () => prototypeWindow.removeEventListener('resize', fit);
    }, []);

    /* 주소창 #해시로 화면을 기억해요 */
    const KEYS = SCREENS.map(([k]) => k);
    const fromHash = () => {
      const h = (prototypeWindow.location.hash || '').replace('#', '');
      return KEYS.includes(h) ? h : 'intro';
    };
    const [view, setView] = React.useState(fromHash);

    React.useEffect(() => {
      const onHash = () => setView(fromHash());
      prototypeWindow.addEventListener('hashchange', onHash);
      return () => prototypeWindow.removeEventListener('hashchange', onHash);
    }, []);

    const go = k => {
      if (!KEYS.includes(k)) return;
      setView(k);
      if (prototypeWindow.location.hash !== '#' + k) prototypeWindow.history.pushState(null, '', '#' + k);
      prototypeWindow.scrollTo({ top: 0 });
    };

    return (
      <div style={{ minHeight: '100vh', background: 'var(--bg-app)', display: 'flex', flexDirection: 'column' }}>
        {/* 화면 — 좁은 창에서는 함께 줄어듭니다 */}
        <div style={{
          flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column',
          zoom: scale
        }}>
          <ScreenView view={view} onGo={go} live />
        </div>

      </div>
    );
  }

