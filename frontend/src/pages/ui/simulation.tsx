// @ts-nocheck -- mechanically preserved v7 screen behavior; typed at the app boundary.
/* eslint-disable */
import React from 'react'
import { PrototypeDialog, PrototypeDialogTitle } from '@/shared/ui/PrototypeDialog'
import { PreviewBalanceTable } from '@/shared/ui/PreviewBalanceTable'
import { A, DS, prototypeWindow } from '@/shared/lib/prototype-runtime'
import { createLayoutHistory, layoutHistory } from '@/features/scenario-draft/layoutHistory'
import { reconcilePlacement, validPreviewLayout } from '@/features/scenario-draft/previewPlacement'
const LFASSET = A;
(function () {
  const { Panel, Button, Badge, TipBox, StatCard, GameCard, LineChart, InsightItem, Input, IconButton, Tabs } = prototypeWindow.DS;
  const A = n => LFASSET(n);

  /* ── 시뮬레이션 돌려보기: 인트로 · 카드 선택 · 유형 선택 ───────── */
  const SIM_STEPS = [['카드 고르기', 'pick'], ['기간 정하기', 'when'], ['유형 정하기', 'type'], ['카드 배치하기', 'place'], ['결과 보기', 'result']];

  const SimStepBar = prototypeWindow.SimStepBar = ({ at }) => (
    <div className="simulation-steps" aria-label="시뮬레이션 진행 단계" style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
      {SIM_STEPS.map(([label, key], k) => {
        const done = k < at, on = k === at;
        return (
          <React.Fragment key={key}>
            {k ? <span style={{ width: 26, height: 1, background: done || on ? 'var(--ink-900)' : 'var(--line)' }} /> : null}
            <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <span style={{
                width: 20, height: 20, borderRadius: 10, boxSizing: 'border-box',
                display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                background: done ? 'var(--ink-900)' : on ? 'var(--brand)' : 'transparent',
                border: '1px solid ' + (done || on ? 'transparent' : 'var(--line-strong)'),
                color: done || on ? 'var(--white)' : 'var(--text-muted)',
                font: 'var(--fw-bold) 10px/1 var(--font-num)'
              }}>{done ? '✓' : k + 1}</span>
              <span style={{
                font: 'var(--fw-' + (on ? 'bold' : 'regular') + ') var(--fs-sm)/1 var(--font-ui)',
                color: on ? 'var(--text-title)' : 'var(--text-muted)'
              }}>{label}</span>
            </span>
          </React.Fragment>
        );
      })}
    </div>
  );

  /* 1. 인트로 — 무엇을 하는 기능인지 3장면 애니메이션 */
  prototypeWindow.SimIntro = function SimIntro({ onNext, onSkip }) {
    const SCENES = [
      { t: '하고 싶은 일을 카드로 골라요', b: '직원 채용, 장비 구입, 광고 확대. 생각하고 있던 일을 카드로 집어 오면 돼요.' },
      { t: '어느 달에 할지 배치해봐요', b: '카드를 달력 위에 배치하면 그때마다 통장에 남는 돈이 어떻게 달라지는지 바로 보여드려요.' },
      { t: '가장 안전한 순서를 찾아드려요', b: '같은 일이라도 순서를 바꾸면 결과가 달라져요. 잔액이 마르지 않는 조합을 찾아드릴게요.' }
    ];
    const [i, setI] = React.useState(0);
    React.useEffect(() => {
      const t = setInterval(() => setI(v => (v + 1) % SCENES.length), 3600);
      return () => clearInterval(t);
    }, []);
    const cur = SCENES[i];

    /* 장면별 그림 — 카드 3장이 뽑히고, 달력에 놓이고, 곡선이 살아납니다 */
    const Art = () => (
      <svg viewBox="0 0 420 200" style={{ width: 420, height: 200, overflow: 'visible' }} aria-hidden="true">
        {/* 카드 3장 */}
        {[0, 1, 2].map(k => {
          const picked = i >= 1;
          const x = picked ? 40 + k * 118 : 118 + k * 30;
          const y = picked ? 96 : 58;
          const rot = picked ? 0 : (k - 1) * 7;
          return (
            <g key={k} style={{ transform: 'translate(' + x + 'px,' + y + 'px) rotate(' + rot + 'deg)', transition: 'transform .8s cubic-bezier(.2,.8,.2,1)' }}>
              <rect width="86" height="56" rx="3" fill="#FFFFFF" stroke="#171514" strokeWidth="1.5" />
              <rect x="12" y="14" width="34" height="5" rx="2.5" fill="#171514" />
              <rect x="12" y="27" width="52" height="4" rx="2" fill="#C9C6C0" />
              <rect x="12" y="37" width="30" height="4" rx="2" fill="#C9C6C0" />
              {i >= 1 ? <circle cx="74" cy="14" r="4" fill="#E8442C" /> : null}
            </g>
          );
        })}
        {/* 달력 눈금 */}
        <g style={{ opacity: i >= 1 ? 1 : 0, transition: 'opacity .6s' }}>
          {Array.from({ length: 12 }, (_, k) => (
            <rect key={k} x={40 + k * 29} y={172} width="18" height="3" fill={k % 3 === 0 ? '#171514' : '#DCD8D1'} />
          ))}
        </g>
        {/* 잔액 곡선 */}
        <path d="M40 78 L 110 62 L 180 88 L 250 46 L 320 70 L 390 30"
          fill="none" stroke="#E8442C" strokeWidth="2.5" strokeLinecap="round"
          pathLength="1" strokeDasharray="1" strokeDashoffset={i === 2 ? 0 : 1}
          style={{ transition: 'stroke-dashoffset 1.4s cubic-bezier(.3,.7,.2,1)', opacity: i === 2 ? 1 : 0 }} />
      </svg>
    );

    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', gap: 34, paddingBottom: 40 }}>
        <SimStepBar at={-1} />
        <Art />
        <div className="simulation-intro-copy" key={i} style={{
          width: 520, display: 'flex', flexDirection: 'column', gap: 10, alignItems: 'center', textAlign: 'center',
          animation: 'lfRise .55s cubic-bezier(.22,.8,.2,1) both'
        }}>
          <span style={{ font: '700 26px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>{cur.t}</span>
          <span style={{ font: '400 15px/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>{cur.b}</span>
        </div>
        <span style={{ display: 'flex', gap: 7 }}>
          {SCENES.map((sc, k) => (
            <button type="button" key={sc.t} onClick={() => setI(k)} aria-label={sc.t} style={{
              all: 'unset', cursor: 'pointer', width: 6, height: 6, borderRadius: 3,
              background: k === i ? 'var(--ink-900)' : 'var(--line)',
              transform: k === i ? 'scale(1.3)' : 'none', transition: 'background .4s, transform .4s'
            }} />
          ))}
        </span>
        <div className="simulation-intro-actions" style={{ width: 380, display: 'flex', flexDirection: 'column', gap: 12, alignItems: 'center' }}>
          <Button variant="primary" size="lg" full trailing="›" onClick={onNext}>카드 고르러 가기</Button>
          <button type="button" onClick={onSkip || onNext} style={{
            all: 'unset', cursor: 'pointer', font: 'var(--fw-regular) var(--fs-sm)/1 var(--font-ui)', color: 'var(--text-muted)'
          }}>설명 건너뛰기 ›</button>
        </div>
      </div>
    );
  };

  /* 2. 카드 고르기 — 분류 레일 · 카드 목록 · 나비효과 패널 */
  const PICK_CATS = [
    ['인력', 'people', [
      ['직원 채용', '월 -280만원', '매출 +8%', 'people'], ['알바 채용', '월 -120만원', '매출 +3%', 'people'],
      ['급여 인상 · 보너스', '월 -60만원', '이직 위험 감소', 'people'], ['근무시간 변경', '월 -40만원', '피크타임 대응', 'people'],
      ['외주 활용', '월 -30만원', '고정비 없음', 'people']]],
    ['매장 · 설비', 'store', [
      ['커피머신 구매', '월 -500만원', '회전율 +12%', 'store'], ['장비 렌탈', '월 -35만원', '초기비용 없음', 'store'],
      ['인테리어 공사', '월 -800만원', '객단가 +6%', 'store'], ['매장 확장 · 이전', '월 -2,000만원', '좌석 +40%', 'store'],
      ['리모델링 · 유지보수', '월 -300만원', '고장 위험 감소', 'store']]],
    ['판매 · 마케팅', 'megaphone', [
      ['광고비 집행', '월 -100만원', '신규 고객 +15%', 'megaphone'], ['배달앱 입점', '월 +180만원', '매출 +18% · 수수료 12%', 'megaphone'],
      ['신메뉴 출시', '월 -80만원', '매출 +7%', 'megaphone'], ['가격 인상', '월 +76만원', '매출 +5%', 'megaphone'],
      ['멤버십 · 쿠폰', '월 -20만원', '재방문 +9%', 'megaphone']]],
    ['자금 · 고정비', 'money', [
      ['대출 상환', '월 -300만원', '이자 부담 감소', 'money'], ['추가 대출', '월 +1,000만원', '월 -45만원 상환', 'money'],
      ['임대료 재계약', '월 -20만원', '2년 고정', 'money'], ['보험 · 세금 정리', '월 -12만원', '연말 부담 감소', 'money']]],
    ['공급 · 운영', 'box', [
      ['원재료 거래처 변경', '월 -45만원', '원가 -8%', 'box'], ['대량 선구매', '월 -400만원', '원가 -12%', 'box'],
      ['재고 관리 개선', '월 -50만원', '폐기 -30%', 'box']]],
    ['외부 변화', 'bolt', [
      ['원재료비 상승', '월 -70만원', '통제 불가', 'megaphone'], ['정산 지연', '월 —', '입금이 3일 늦어져요', 'box'],
      ['매출 급감', '월 -230만원', '비수기 · 경기', 'megaphone'], ['돌발 지출', '월 -100만원', '수리 · 사고', 'bolt']]]
  ];

  /* 카드를 고르면 무엇이 연달아 벌어지는지 */
  const RIPPLE = {
    '직원 채용': { sum: '3개월 뒤부터 남는 돈이 늘어나요',
      chain: [['급여가 매달 나가요', '-2,800,000원', 'out'], ['피크타임에 손님을 더 받아요', '주문 +14%', 'in'],
        ['매출이 올라요', '+2,240,000원', 'in'], ['재료비도 같이 올라요', '-680,000원', 'out']],
      net: '-1,240,000원', netNote: '첫 달 · 3개월 뒤 +420,000원',
      warn: '4대보험과 퇴직금 적립이 더해지면 실제 부담은 월 320만원에 가까워요.',
      with: ['광고비 집행', '신메뉴 출시'], vs: ['직원 1명 줄이기'] },
    '커피머신 구매': { sum: '한 번에 크게 나가고, 천천히 돌아와요',
      chain: [['장비값을 한 번에 내요', '-5,000,000원', 'out'], ['한 잔 뽑는 시간이 줄어요', '회전율 +12%', 'in'],
        ['피크타임 매출이 올라요', '+840,000원', 'in'], ['유지보수비가 붙어요', '-60,000원', 'out']],
      net: '+780,000원', netNote: '매달 · 원금 회수 7개월',
      warn: '구매한 달에 잔액이 500만원 줄어요. 급여일과 겹치지 않게 배치해야 해요.',
      with: ['직원 채용'], vs: ['장비 렌탈'] },
    '광고비 집행': { sum: '쓴 만큼 바로 손님이 늘어요',
      chain: [['광고비를 매달 내요', '-1,000,000원', 'out'], ['새 손님이 들어와요', '신규 +15%', 'in'],
        ['매출이 올라요', '+1,800,000원', 'in'], ['재료비가 따라 올라요', '-540,000원', 'out']],
      net: '+260,000원', netNote: '매달 · 광고를 멈추면 2개월 안에 원래대로',
      warn: '주방이 감당할 수 있는 주문량을 넘으면 대기시간이 늘어 재방문이 떨어져요.',
      with: ['직원 채용', '배달앱 입점'], vs: [] },
    '배달앱 입점': { sum: '매출은 늘지만 수수료가 따라와요',
      chain: [['주문이 늘어요', '+18%', 'in'], ['매출이 올라요', '+2,160,000원', 'in'],
        ['수수료를 떼요', '-259,000원', 'out'], ['포장재가 더 들어요', '-140,000원', 'out']],
      net: '+1,761,000원', netNote: '매달 · 정산은 주 1회 들어와요',
      warn: '배달 주문이 몰리면 홀 손님 대기가 길어질 수 있어요.',
      with: ['광고비 집행'], vs: [] },
    '가격 인상': { sum: '비용 없이 올릴 수 있지만 손님이 줄 수 있어요',
      chain: [['객단가가 올라요', '+5%', 'in'], ['매출이 올라요', '+765,000원', 'in'],
        ['손님이 조금 줄어요', '-3%', 'out']],
      net: '+306,000원', netNote: '매달 · 2개월 뒤 회복 예상',
      warn: '주변 카페 가격과 비교해 500원 이상 올리면 이탈이 커질 수 있어요.',
      with: ['신메뉴 출시'], vs: [] },
    '대출 상환': { sum: '지금 크게 나가지만 매달이 가벼워져요',
      chain: [['원금을 한 번에 갚아요', '-3,000,000원', 'out'], ['이자가 사라져요', '+120,000원', 'in'],
        ['월 상환금이 줄어요', '+450,000원', 'in']],
      net: '+570,000원', netNote: '매달 · 갚은 달만 300만원 감소',
      warn: '갚은 달의 잔액이 가장 적게 남아요. 성수기 직후에 배치하는 게 안전해요.',
      with: [], vs: ['추가 대출'] }
  };
  Object.assign(RIPPLE, {
    '알바 채용': { sum: '가볍게 사람을 늘리는 방법이에요',
      chain: [['시급이 매달 나가요', '-1,200,000원', 'out'], ['피크타임 주문을 더 받아요', '주문 +6%', 'in'],
        ['매출이 올라요', '+960,000원', 'in'], ['재료비도 올라요', '-290,000원', 'out']],
      net: '-530,000원', netNote: '매달 · 주 15시간 미만이면 주휴수당 없음',
      warn: '주 15시간을 넘으면 주휴수당이 붙어 월 부담이 20만원가량 늘어요.',
      with: ['광고비 집행'], vs: ['직원 채용'] },
    '급여 인상 · 보너스': { sum: '지금 나가는 돈은 늘지만 사람이 남아요',
      chain: [['급여가 올라가요', '-600,000원', 'out'], ['이직이 줄어요', '재채용 비용 절감', 'in'],
        ['숙련도가 유지돼요', '주문 처리 +4%', 'in']],
      net: '-320,000원', netNote: '매달 · 재채용 1회 비용은 약 180만원',
      warn: '한 번 올린 급여는 내리기 어려워요. 성수기 매출로만 감당되는 수준이면 위험해요.',
      with: ['직원 채용'], vs: [] },
    '근무시간 변경': { sum: '돈을 더 쓰지 않고 매출을 옮기는 방법이에요',
      chain: [['한가한 시간대를 줄여요', '+320,000원', 'in'], ['붐비는 시간에 사람을 더 둬요', '-400,000원', 'out'],
        ['대기 이탈이 줄어요', '주문 +5%', 'in'], ['매출이 올라요', '+760,000원', 'in']],
      net: '+680,000원', netNote: '매달 · 첫 달은 적응 기간',
      warn: '영업시간을 줄이면 단골 일부가 다른 가게로 옮겨갈 수 있어요.',
      with: ['알바 채용'], vs: [] },
    '외주 활용': { sum: '고정비를 늘리지 않고 일을 넘겨요',
      chain: [['건당 비용을 내요', '-300,000원', 'out'], ['직원이 본업에 집중해요', '주문 처리 +3%', 'in'],
        ['야근 수당이 줄어요', '+180,000원', 'in']],
      net: '-120,000원', netNote: '일이 있는 달에만 · 고정비 증가 없음',
      warn: '일이 몰리는 달에는 외주 단가가 올라 예상보다 더 나갈 수 있어요.',
      with: [], vs: ['직원 채용'] },
    '장비 렌탈': { sum: '목돈 없이 시작하지만 오래 쓰면 비싸요',
      chain: [['매달 렌탈료를 내요', '-350,000원', 'out'], ['수리비를 안 내요', '+60,000원', 'in'],
        ['회전율이 올라요', '+8%', 'in'], ['매출이 올라요', '+560,000원', 'in']],
      net: '+270,000원', netNote: '매달 · 17개월 넘게 쓰면 구매가 더 저렴',
      warn: '중도 해지하면 위약금이 남은 기간의 30%까지 나올 수 있어요.',
      with: [], vs: ['커피머신 구매'] },
    '인테리어 공사': { sum: '크게 쓰고 천천히 돌아와요',
      chain: [['공사비를 한 번에 내요', '-8,000,000원', 'out'], ['공사 기간에 문을 닫아요', '-2,400,000원', 'out'],
        ['객단가가 올라요', '+6%', 'in'], ['매출이 올라요', '+918,000원', 'in']],
      net: '+918,000원', netNote: '매달 · 원금 회수 12개월',
      warn: '공사 2주 동안 매출이 0에 가까워요. 비수기에 놓아야 손실이 적어요.',
      with: ['신메뉴 출시'], vs: ['매장 확장 · 이전'] },
    '매장 확장 · 이전': { sum: '가장 크게 걸고 가장 크게 바뀌어요',
      chain: [['보증금과 공사비가 나가요', '-20,000,000원', 'out'], ['좌석이 늘어요', '+40%', 'in'],
        ['매출이 올라요', '+4,590,000원', 'in'], ['임대료가 올라요', '-800,000원', 'out'],
        ['사람이 더 필요해요', '-2,800,000원', 'out']],
      net: '+990,000원', netNote: '매달 · 원금 회수 20개월',
      warn: '이전하면 기존 단골의 30%가량이 떨어져 나가요. 회복에 6개월쯤 걸려요.',
      with: ['직원 채용'], vs: ['인테리어 공사'] },
    '리모델링 · 유지보수': { sum: '큰 고장을 미리 막는 지출이에요',
      chain: [['수리비를 내요', '-3,000,000원', 'out'], ['갑작스러운 고장이 줄어요', '휴업 위험 감소', 'in'],
        ['월 수리비가 줄어요', '+150,000원', 'in']],
      net: '+150,000원', netNote: '매달 · 고장 1회 손실은 약 200만원',
      warn: '미루면 성수기 한복판에 고장 나 하루 매출을 통째로 잃을 수 있어요.',
      with: [], vs: [] },
    '신메뉴 출시': { sum: '적게 쓰고 손님을 다시 부르는 카드예요',
      chain: [['개발과 재료 준비에 써요', '-800,000원', 'out'], ['재방문이 늘어요', '+9%', 'in'],
        ['매출이 올라요', '+1,071,000원', 'in'], ['재료 종류가 늘어 폐기가 생겨요', '-120,000원', 'out']],
      net: '+951,000원', netNote: '매달 · 두 달 뒤 효과가 절반으로',
      warn: '메뉴가 늘면 조리 시간이 길어져 피크타임 대기가 늘 수 있어요.',
      with: ['광고비 집행', '가격 인상'], vs: [] },
    '멤버십 · 쿠폰': { sum: '있는 손님을 더 자주 오게 해요',
      chain: [['할인 비용이 나가요', '-200,000원', 'out'], ['재방문이 늘어요', '+9%', 'in'],
        ['매출이 올라요', '+1,071,000원', 'in']],
      net: '+871,000원', netNote: '매달 · 신규 유입 효과는 거의 없음',
      warn: '할인율이 15%를 넘으면 원래 제값 내던 손님까지 할인가로 사요.',
      with: ['신메뉴 출시'], vs: ['가격 인상'] },
    '추가 대출': { sum: '지금 숨통이 트이고 매달이 무거워져요',
      chain: [['목돈이 들어와요', '+10,000,000원', 'in'], ['원리금을 매달 갚아요', '-450,000원', 'out'],
        ['잔액 부족 위험이 사라져요', '안전마진 확보', 'in']],
      net: '-450,000원', netNote: '매달 · 24개월 상환',
      warn: '매출이 지금 수준에 머물면 상환 부담만 남아요. 쓸 곳이 정해졌을 때만 받으세요.',
      with: ['커피머신 구매'], vs: ['대출 상환'] },
    '임대료 재계약': { sum: '작지만 2년 내내 이어지는 절감이에요',
      chain: [['월 임대료가 내려가요', '+200,000원', 'in'], ['2년간 고정돼요', '인상 위험 없음', 'in']],
      net: '+200,000원', netNote: '매달 · 2년간 총 480만원',
      warn: '계약을 길게 묶으면 이전이 필요해질 때 위약금이 생겨요.',
      with: [], vs: ['매장 확장 · 이전'] },
    '보험 · 세금 정리': { sum: '작은 돈이지만 연말 부담이 줄어요',
      chain: [['불필요한 보험을 정리해요', '+120,000원', 'in'], ['공제 항목을 챙겨요', '연말 환급 +80만원', 'in']],
      net: '+120,000원', netNote: '매달 · 연말 환급은 1회',
      warn: '보장을 줄이면 사고가 났을 때 자비로 부담해야 할 수 있어요.',
      with: [], vs: [] },
    '원재료 거래처 변경': { sum: '매달 새는 돈을 줄이는 카드예요',
      chain: [['원가가 내려가요', '+450,000원', 'in'], ['거래처를 바꾸는 데 시간이 들어요', '-100,000원', 'out'],
        ['품질이 달라질 수 있어요', '재방문 -2%', 'out']],
      net: '+112,000원', netNote: '매달 · 첫 달만 전환 비용',
      warn: '맛이 달라졌다는 반응이 나오면 되돌리는 데 두 달쯤 걸려요.',
      with: ['대량 선구매'], vs: [] },
    '대량 선구매': { sum: '한 번에 크게 사서 단가를 낮춰요',
      chain: [['목돈이 한 번에 나가요', '-4,000,000원', 'out'], ['단가가 내려가요', '+384,000원', 'in'],
        ['보관 공간과 폐기 위험이 생겨요', '-80,000원', 'out']],
      net: '+304,000원', netNote: '매달 · 6개월치 물량 기준',
      warn: '사는 달의 잔액이 400만원 줄어요. 급여일과 같은 달은 피하세요.',
      with: ['원재료 거래처 변경', '재고 관리 개선'], vs: [] },
    '재고 관리 개선': { sum: '버리는 돈을 줄이는 가장 싼 방법이에요',
      chain: [['관리 도구에 써요', '-500,000원', 'out'], ['폐기가 줄어요', '+280,000원', 'in'],
        ['품절로 놓치던 주문이 줄어요', '+150,000원', 'in']],
      net: '+430,000원', netNote: '매달 · 첫 달만 도입 비용',
      warn: '직원이 기록을 계속 남겨야 효과가 나요. 두 달 지나면 흐지부지되기 쉬워요.',
      with: ['대량 선구매'], vs: [] },
    '원재료비 상승': { sum: '내가 정할 수 없는 지출이 늘어요',
      chain: [['재료 단가가 올라요', '-700,000원', 'out'], ['원가율이 올라가요', '38% → 43%', 'out'],
        ['남는 돈이 줄어요', '-700,000원', 'out']],
      net: '-700,000원', netNote: '매달 · 원자재 시세에 따라 달라져요',
      warn: '가격을 올리거나 거래처를 바꾸지 않으면 그대로 남는 돈이 줄어요.',
      with: ['가격 인상', '원재료 거래처 변경'], vs: [] },
    '정산 지연': { sum: '벌었지만 아직 통장에 없는 상태예요',
      chain: [['입금이 늦어져요', '+3일', 'out'], ['그날 통장 남는 돈이 적어요', '-1,240,000원', 'out'],
        ['매출 자체는 그대로예요', '변화 없음', 'in']],
      net: '-1,240,000원', netNote: '지연된 기간만 · 매출 손실은 아님',
      warn: '급여일과 겹치면 돈이 있는데도 잔액이 모자라는 일이 생겨요.',
      with: [], vs: [] },
    '매출 급감': { sum: '가장 자주 겪고 가장 아픈 변화예요',
      chain: [['손님이 줄어요', '-15%', 'out'], ['매출이 줄어요', '-2,295,000원', 'out'],
        ['재료비는 같이 줄어요', '+688,000원', 'in'], ['임대료와 급여는 그대로예요', '변화 없음', 'out']],
      net: '-1,607,000원', netNote: '매달 · 비수기 2–3개월 기준',
      warn: '고정비가 그대로라 두 달만 이어져도 잔액이 320만원 줄어요.',
      with: [], vs: [] },
    '돌발 지출': { sum: '언제 올지 모르지만 반드시 오는 지출이에요',
      chain: [['수리비가 한 번에 나가요', '-1,000,000원', 'out'], ['고치는 동안 매출이 줄어요', '-400,000원', 'out']],
      net: '-1,400,000원', netNote: '한 번 · 1년에 평균 2회',
      warn: '남는 돈이 적은 달에 겹치면 바로 마이너스가 돼요. 여윳돈을 남겨두는 이유예요.',
      with: ['리모델링 · 유지보수'], vs: [] }
  });

  prototypeWindow.LF_RIPPLE = RIPPLE;

  const RIPPLE_FALLBACK = { sum: '이 카드를 배치하면 이렇게 이어져요',
    chain: [['비용이 나가요', '카드에 적힌 만큼', 'out'], ['기대 효과가 생겨요', '카드에 적힌 만큼', 'in']],
    net: '배치한 달에 따라 달라져요', netNote: '다음 단계에서 계산해드려요',
    warn: '카드를 배치한 달에 따라 결과가 크게 달라져요.', with: [], vs: [] };

  /* 이 줄의 숫자가 어디서 나온 값인지 */
  const SRC_OF = t => {
    if (/급여|시급|렌탈료|공사비|장비값|광고비|수수료|원금|보증금|비용을|관리 도구|개발과|할인 비용|외주|목돈|수리비를|렌탈/.test(t)) return ['내가 정하는 값', 'set'];
    if (/매출|주문|손님|객단가|재방문|신규|회전율|단가가 올라|이탈|좌석/.test(t)) return ['소상공인365 동네 평균', 'gov'];
    if (/재료비|원가|폐기|재고|유지보수|임대료|이자|상환|정산|잔액|입금|포장재|공과금|보험/.test(t)) return ['내 거래 내역', 'own'];
    return ['추정', 'guess'];
  };
  const SRC_TONE = { set: 'var(--text-muted)', gov: 'var(--brand)', own: 'var(--money-in)', guess: 'var(--ink-300)' };

  const LINE_PATHS = {
    people: 'M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 7a4 4 0 1 0 0 8 4 4 0 0 0 0-8 M22 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75',
    store: 'M3 9.5 5 3h14l2 6.5 M3 9.5a3 3 0 0 0 6 0 3 3 0 0 0 6 0 3 3 0 0 0 6 0 M5 12v9h14v-9 M9 21v-6h6v6',
    megaphone: 'M3 11v3a1 1 0 0 0 1 1h2l4 4V6L6 10H4a1 1 0 0 0-1 1Z M15 8a5 5 0 0 1 0 8 M18.5 5a9 9 0 0 1 0 14',
    money: 'M2 6h20v12H2z M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6 M6 10v.01 M18 14v.01',
    box: 'M21 8 12 3 3 8v8l9 5 9-5V8Z M3 8l9 5 9-5 M12 13v8',
    bolt: 'M13 2 4 14h7l-1 8 9-12h-7l1-8Z',
    pencil: 'M17 3a2.8 2.8 0 0 1 4 4L7.5 20.5 2 22l1.5-5.5Z M15 5l4 4',
    lock: 'M5 11h14v10H5z M8 11V7a4 4 0 0 1 8 0v4',
    unlock: 'M5 11h14v10H5z M8 11V7a4 4 0 0 1 7.7-1.5',
    chart: 'M3 3v18h18 M7 15l4-5 3 3 4-6',
    butterfly: 'M12 6.6v10.8 M12 17.4c-3.2 3.6-6.1 1.6-6.1 1.6-2.5-1.6-2-5.2-.4-6.2-2.7-.8-3.4-4.9.5-6.3C9.6 5.3 12 8.2 12 8.2 M12 17.4c3.2 3.6 6.1 1.6 6.1 1.6 2.5-1.6 2-5.2.4-6.2 2.7-.8 3.4-4.9-.5-6.3C14.4 5.3 12 8.2 12 8.2 M12 6.6 9.8 3.8 M12 6.6 14.2 3.8'
  };
  prototypeWindow.lineIcon = (name, size = 18) => (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor"
      strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" style={{ flex: '0 0 auto' }}>
      {(LINE_PATHS[name] || LINE_PATHS.box).split(' M').map((d, i) => (
        <path key={i} d={i ? 'M' + d : d} />
      ))}
    </svg>
  );

  prototypeWindow.SimPick = function SimPick({ onNext, onBack, picked, amounts, draftState, onDraftChange }) {
    const [sel, setSel] = React.useState(() => picked ?? ['직원 채용', '광고비 집행']);
    const [moneyValues, setMoneyValues] = React.useState(() => ({ ...(amounts || prototypeWindow.SIM_MONEY) }));
    const cancelledAmount = React.useRef(false);
    const [amountError, setAmountError] = React.useState(null);
    const [cat, setCat] = React.useState('인력');
    const [q, setQ] = React.useState('');
    const [focus, setFocus] = React.useState(null);
    const [amtOn, setAmtOn] = React.useState(null);
    const [amtVal, setAmtVal] = React.useState('');
    const [mine, setMine] = React.useState(() => structuredClone(draftState?.mine || []));
    const [draft, setDraft] = React.useState({ name: '' });
    const [making, setMaking] = React.useState(null);
    /* AI가 낸 연쇄를 사장님이 고치거나 더할 수 있게 */
    const [editing, setEditing] = React.useState(null);
    const [chainEdit, setChainEdit] = React.useState(() => structuredClone(draftState?.chainEdit || {}));
    React.useEffect(() => { onDraftChange?.(sel, moneyValues, { mine, chainEdit }); }, [sel, moneyValues, mine, chainEdit]);
    const [hist, setHist] = React.useState({ past: [], future: [] });
    const commit = next => { setHist(h => ({ past: [...h.past, chainEdit], future: [] })); setChainEdit(next); };
    const undo = () => {
      if (!hist.past.length) return;
      const prev = hist.past[hist.past.length - 1];
      setHist({ past: hist.past.slice(0, -1), future: [chainEdit, ...hist.future] });
      setChainEdit(prev);
    };
    const redo = () => {
      if (!hist.future.length) return;
      const nx = hist.future[0];
      setHist({ past: [...hist.past, chainEdit], future: hist.future.slice(1) });
      setChainEdit(nx);
    };

    const defWhen = (ci, dir) => (ci === 0 ? '실행하는 달부터' : dir === 'in' ? ci + '개월 뒤부터 매달' : '실행하는 달부터 매달');
    const slot = n2 => chainEdit[n2] || { over: {}, added: [], hidden: {} };
    const rows = (n2, r2) => {
      const cur2 = slot(n2);
      const base = r2.chain.map(([t, v, dir], ci) => ({ id: 'b' + ci, t, v, dir, when: defWhen(ci, dir) }));
      const mine = (cur2.added || []).map((m2, k) => ({ ...m2, id: 'a' + k, mine: true }));
      return [...base, ...mine]
        .filter(row => !(cur2.hidden || {})[row.id])
        .map(row => ({ ...row, ...((cur2.over || {})[row.id] || {}) }));
    };
    const setRow = (n2, id, patch) => {
      const cur2 = slot(n2);
      commit({ ...chainEdit, [n2]: { ...cur2, over: { ...cur2.over, [id]: { ...(cur2.over || {})[id], ...patch } } } });
    };
    const addRow = n2 => {
      const cur2 = slot(n2);
      commit({ ...chainEdit, [n2]: { ...cur2, added: [...(cur2.added || []), { t: '', v: '-500,000원', dir: 'out', when: '실행하는 달부터 매달' }] } });
    };
    const dropRow = (n2, id) => {
      const cur2 = slot(n2);
      commit({ ...chainEdit, [n2]: { ...cur2, hidden: { ...(cur2.hidden || {}), [id]: true } } });
    };
    const MAX = Infinity;

    const ALL_CATS = [...PICK_CATS, ['직접 입력', 'pencil', mine]];
    const meta = Object.fromEntries(ALL_CATS.flatMap(([g, , items]) => items.map(it => [it[0], { g: it[4] || g, cost: it[1], eff: it[2], icon: it[3] }])));
    const toggle = n => setSel(v => (v.includes(n) ? v.filter(x => x !== n) : v.length >= MAX ? v : [...v, n]));

    const searching = q.trim().length > 0;
    const items = searching
      ? ALL_CATS.flatMap(([, , its]) => its).filter(it => it[0].includes(q))
      : (ALL_CATS.find(c => c[0] === cat) || ALL_CATS[0])[2];
    /* 입력한 말에서 분류·금액·효과를 뽑아냅니다 */
    const GUESS = [
      [/채용|알바|직원|사람|급여|인건/, '인력', 'people', '월 -180만원', '매출 +6% 예상'],
      [/기계|장비|머신|인테리어|공사|매장|이전|확장|리모델|수리/, '매장 · 설비', 'store', '-500만원', '회전율 +8% 예상'],
      [/광고|홍보|마케팅|배달|메뉴|가격|쿠폰|멤버십|SNS|이벤트/, '판매 · 마케팅', 'megaphone', '월 -80만원', '매출 +9% 예상'],
      [/대출|상환|이자|임대|보험|세금|자금/, '자금 · 고정비', 'money', '-300만원', '고정비 조정'],
      [/원재료|재료|거래처|재고|구매|납품|공급/, '공급 · 운영', 'box', '월 -45만원', '원가 -8% 예상'],
      [/상승|급감|지연|사고|돌발|위기/, '외부 변화', 'bolt', '월 -70만원', '통제 불가']
    ];
    const addMine = () => {
      const n = draft.name.trim();
      if (!n || meta[n] || making) return;
      setMaking(n);
      setDraft({ name: '' });
      setTimeout(() => {
        const hit = GUESS.find(g => g[0].test(n));
        const [, g, icon, cost, eff] = hit || [null, '직접 입력', 'pencil', '-100만원', '효과 확인 중'];
        setMine(v => [...v, [n, cost, eff, icon, g]]);
        setSel(v => (v.includes(n) ? v : [...v, n]));
        setMaking(null);
      }, 1800);
    };


    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 20 }}>

        {/* 제목 + 고른 카드 */}
        <div className="simulation-heading" style={{ display: 'flex', alignItems: 'flex-end', gap: 20 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6 }}>
            <SimStepBar at={0} />
            <span style={{ font: '700 24px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', paddingTop: 10 }}>
              올해 해보려는 일을 골라주세요
            </span>
          </span>
          <span style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <Button variant="secondary" size="lg" icon="‹" onClick={onBack}>이전</Button>
            <Button variant="primary" size="lg" trailing="›" disabled={!sel.length} onClick={() => onNext && onNext(sel)}>
              {sel.length ? sel.length + '장으로 시작' : '카드를 골라주세요'}
            </Button>
          </span>
        </div>

        <div style={{
          display: 'flex', alignItems: 'flex-start', gap: 10,
          padding: '13px 16px', border: '1px solid var(--line)'
        }}>
          <span style={{ flex: '0 0 auto', alignSelf: 'center', font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
            고른 카드 <span style={{ fontFamily: 'var(--font-num)', color: 'var(--text-title)' }}>{sel.length}</span>
          </span>
          <span style={{ width: 1, alignSelf: 'stretch', minHeight: 16, background: 'var(--line)' }} />
          <span style={{ flex: 1, minWidth: 0, display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
          {sel.length === 0 ? (
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>아직 고른 카드가 없어요.</span>
          ) : sel.map(n => (
            <span key={n} style={{
              display: 'inline-flex', alignItems: 'center', gap: 7, padding: '6px 8px 6px 7px',
              background: 'var(--ivory-100)', border: '1px solid var(--line)'
            }}>
              <span style={{ display: 'inline-flex', color: 'var(--text-muted)' }}>{prototypeWindow.lineIcon((meta[n] || {}).icon || 'box', 14)}</span>
              <button type="button" onClick={() => { if (meta[n]) setCat(meta[n].g); setQ(''); setFocus(n); }} style={{
                all: 'unset', cursor: 'pointer', font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-title)'
              }}>{n}</button>
              <button type="button" onClick={() => toggle(n)} aria-label="빼기" style={{
                all: 'unset', cursor: 'pointer', color: 'var(--text-muted)', font: 'var(--fw-regular) 13px/1 var(--font-ui)'
              }}>×</button>
            </span>
          ))}
          </span>
          {sel.length ? (
            <button type="button" onClick={() => setSel([])} style={{
              all: 'unset', cursor: 'pointer', flex: '0 0 auto', alignSelf: 'center',
              display: 'inline-flex', alignItems: 'center', gap: 5,
              font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
            }}>
              <span style={{ font: 'var(--fw-regular) 13px/1 var(--font-ui)' }}>↺</span>
              모두 지우기
            </button>
          ) : null}
        </div>

        <div className="simulation-pick-columns" style={{ display: 'grid', gridTemplateColumns: '190px minmax(0, 1fr)', gap: 24, alignItems: 'start' }}>

          {/* 분류 레일 */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12, position: 'sticky', top: 12 }}>
            <input value={q} onChange={e => setQ(e.target.value)} placeholder="카드 검색"
              style={{
                all: 'unset', boxSizing: 'border-box', width: '100%', padding: '10px 12px',
                border: '1px solid var(--line-strong)',
                font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-title)'
              }} />
            <div style={{ display: 'flex', flexDirection: 'column' }}>
            {ALL_CATS.map(([g, ic, its], k) => {
              const on = !searching && cat === g;
              const picked = its.filter(it => sel.includes(it[0])).length;
              return (
                <button type="button" key={g} onClick={() => { setQ(''); setCat(g); }} style={{
                  all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 9,
                  padding: '13px 12px', boxSizing: 'border-box',
                  borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)'),
                  background: on ? 'var(--ink-900)' : 'transparent',
                  transition: 'background .16s'
                }}>
                  <span style={{ display: 'inline-flex', color: on ? 'var(--white)' : 'var(--text-muted)' }}>{prototypeWindow.lineIcon(ic, 17)}</span>
                  <span style={{
                    flex: 1, minWidth: 0, font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)',
                    color: on ? 'var(--white)' : 'var(--text-body)'
                  }}>{g}</span>
                  <span style={{
                    font: 'var(--fw-bold) 10px/1 var(--font-num)',
                    color: on ? 'var(--white)' : picked ? 'var(--brand)' : 'var(--ink-300)'
                  }}>{picked ? picked + '/' + its.length : its.length}</span>
                </button>
              );
            })}
            <span style={{ borderTop: '1px solid var(--line)' }} />
            </div>
          </div>

          {/* 카드 목록 */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12, minWidth: 0 }}>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
              {searching ? '‘' + q + '’ 검색 결과 ' + items.length + '개'
                : cat === '직접 입력' ? '내가 만든 카드 ' + items.length + '개'
                : cat + ' ' + items.length + '개'}
            </span>

            {cat === '직접 입력' && !searching ? (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: 20, border: '1px solid var(--line-strong)' }}>
                <span style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
                  <span style={{ font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>카드 직접 만들기</span>
                  <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                    목록에 없는 일도 적어주세요. 분류와 예상 금액은 AI가 채워드려요.
                  </span>
                </span>
                <span style={{ display: 'flex', gap: 8 }}>
                  <input value={draft.name} onChange={e => setDraft(d => ({ ...d, name: e.target.value }))}
                    onKeyDown={e => { if (e.key === 'Enter') addMine(); }}
                    disabled={!!making}
                    placeholder="무엇을 하실 건가요? (예: 커피 트럭 운영)"
                    style={{
                      all: 'unset', boxSizing: 'border-box', flex: 1, padding: '11px 13px',
                      border: '1px solid var(--line-strong)',
                      font: 'var(--fw-regular) var(--fs-sm)/1.4 var(--font-ui)', color: 'var(--text-title)'
                    }} />
                  <Button variant="primary" size="lg" disabled={!draft.name.trim() || !!making} onClick={addMine}>
                    카드 만들기
                  </Button>
                </span>

                {making ? (
                  <span style={{
                    display: 'flex', alignItems: 'center', gap: 12, padding: '16px 4px',
                    animation: 'lfRise .3s cubic-bezier(.22,.8,.2,1) both'
                  }}>
                    <span style={{
                      width: 20, height: 20, flex: '0 0 auto', borderRadius: 10, boxSizing: 'border-box',
                      border: '2px solid var(--line)', borderTopColor: 'var(--ink-900)',
                      animation: 'lfSpin .8s linear infinite'
                    }} />
                    <span style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
                      <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.4 var(--font-ui)', color: 'var(--text-title)' }}>
                        AI를 활용해 나비효과를 분석중이에요
                      </span>
                      <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                        ‘{making}’ 카드를 만드는 중이에요. 잠시만 기다려주세요.
                      </span>
                    </span>
                  </span>
                ) : null}
              </div>
            ) : null}

            <div style={{
              display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(min(340px, 100%), 1fr))',
              columnGap: 28, alignContent: 'start'
            }}>
              {items.length === 0 ? (
                <span style={{ gridColumn: '1 / -1', padding: '40px 0', textAlign: 'center', font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                  {cat === '직접 입력' ? (making ? '' : '위에서 카드를 만들면 여기에 쌓여요.') : '맞는 카드가 없어요.'}
                </span>
              ) : items.map((it, k) => {
                const [name, cost, eff, ic] = it;
                const on = sel.includes(name);
                const isFocus = focus === name;
                const full = !on && sel.length >= MAX;
                return (
                  <React.Fragment key={name}>
                  <div style={{
                    display: 'flex', alignItems: 'center', gap: 10, padding: '13px 4px',
                    borderTop: '1px solid ' + (k > 1 ? 'var(--line-soft)' : 'var(--line)'),
                    background: isFocus ? 'var(--ivory-100)' : 'transparent',
                    boxShadow: isFocus ? 'inset 2px 0 0 var(--ink-900)' : 'none',
                    opacity: full ? 0.45 : 1, transition: 'background .16s'
                  }}>
                    <span style={{ flex: 1, minWidth: 0, display: 'flex', alignItems: 'center', gap: 12 }}>
                      <span style={{
                        width: 32, height: 32, flex: '0 0 auto', display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                        background: 'var(--white)', border: '1px solid var(--line)', color: 'var(--text-body)'
                      }}>{prototypeWindow.lineIcon(ic, 17)}</span>
                      <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                        <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                          <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{name}</span>
                          {it[4] ? <span style={{
                            padding: '2px 6px', background: 'var(--ivory-100)',
                            font: 'var(--fw-bold) 9px/1.4 var(--font-ui)', color: 'var(--text-muted)'
                          }}>AI 분류 · {it[4]}</span> : null}
                        </span>
                      </span>
                    </span>
                    <span style={{ flex: '0 0 auto', display: 'flex', alignItems: 'center', gap: 14 }}>
                      {(() => {
                        const money = moneyValues[name];
                        const editable = money != null && cost.indexOf('—') < 0;
                        const commit = () => {
                          if (cancelledAmount.current) return;
                          const text = String(amtVal).trim();
                          const v = Number(text);
                          if (!/^-?\d+(?:\.\d{1,4})?$/.test(text) || !Number.isSafeInteger(Math.round(v * 10000))) {
                            setAmountError('금액을 숫자로 입력해주세요. 소수점은 4자리까지 가능해요.'); return;
                          }
                          cancelledAmount.current = true;
                          setMoneyValues(values => ({ ...values, [name]: v }));
                          setAmountError(null); setAmtOn(null);
                        };
                        if (!editable) {
                          return (
                            <span style={{ minWidth: 108, textAlign: 'right', whiteSpace: 'nowrap',
                              font: 'var(--fw-bold) 15px/1 var(--font-num)', color: 'var(--ink-300)' }}>
                              {cost.split(' ').slice(1).join(' ')}
                            </span>
                          );
                        }
                        if (amtOn === name) {
                          return (
                            <span style={{ minWidth: 108, display: 'inline-flex', alignItems: 'center', justifyContent: 'flex-end', gap: 4 }}>
                              <input autoFocus aria-label={name + ' 금액 (만원)'} value={amtVal}
                                onChange={e => setAmtVal(e.target.value)}
                                onKeyDown={e => { if (e.key === 'Enter') commit(); if (e.key === 'Escape') { cancelledAmount.current = true; setAmountError(null); setAmtOn(null); } }}
                                onBlur={commit}
                                onClick={e => e.stopPropagation()}
                                style={{
                                  all: 'unset', boxSizing: 'border-box', width: 66, textAlign: 'right',
                                  padding: '5px 7px', background: 'var(--white)', border: '1.5px solid var(--ink-900)',
                                  borderRadius: 7, fontVariantNumeric: 'tabular-nums',
                                  font: 'var(--fw-bold) 14px/1 var(--font-num)', color: 'var(--text-title)'
                                }} />
                              <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}>만원</span>
                              {amountError && <span role="alert" style={{ maxWidth: 180, whiteSpace: 'normal', fontSize: 12 }}>{amountError}</span>}
                            </span>
                          );
                        }
                        return (
                          <button type="button" title="금액 고치기"
                            onClick={e => { e.stopPropagation(); cancelledAmount.current = false; setAmountError(null); setAmtVal(String(money)); setAmtOn(name); }}
                            style={{
                              all: 'unset', cursor: 'pointer', boxSizing: 'border-box', minWidth: 108,
                              display: 'inline-flex', alignItems: 'baseline', justifyContent: 'flex-end', gap: 5,
                              padding: '4px 6px', borderRadius: 8, whiteSpace: 'nowrap'
                            }}>
                            <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{cost.split(' ')[0]}</span>
                            <span style={{
                              fontVariantNumeric: 'tabular-nums',
                              font: 'var(--fw-bold) 15px/1 var(--font-num)',
                              color: money < 0 ? 'var(--brand-deep)' : 'var(--money-in)'
                            }}>{(money > 0 ? '+' : '') + money.toLocaleString()}만원</span>
                            <span style={{ display: 'inline-flex', alignSelf: 'center', color: 'var(--ink-300)' }}>{prototypeWindow.lineIcon('pencil', 12)}</span>
                          </button>
                        );
                      })()}
                      <button type="button" onClick={() => toggle(name)} disabled={full} style={{
                        all: 'unset', cursor: full ? 'default' : 'pointer',
                        padding: '7px 13px', border: '1px solid ' + (on ? 'var(--ink-900)' : 'var(--line-strong)'),
                        background: on ? 'var(--ink-900)' : 'transparent',
                        color: on ? 'var(--white)' : 'var(--text-body)',
                        font: 'var(--fw-bold) var(--fs-xs)/1.4 var(--font-ui)', whiteSpace: 'nowrap'
                      }}>{on ? '✓ 담음' : '담기'}</button>
                    </span>
                  </div>
                  {isFocus ? (() => {
                    const r = RIPPLE[name] || RIPPLE_FALLBACK;
                    const ed = editing === name;
                    const list = rows(name, r);
                    return (
                      <div className="simulation-card-detail" style={{
                        display: 'grid', gridTemplateColumns: 'minmax(0, 1fr) 320px', gap: 48,
                        padding: '26px 24px 30px 54px', background: 'var(--ivory-100)',
                        animation: 'lfCollapse .24s cubic-bezier(.2,.8,.2,1) both'
                      }}>
                        {/* 왼쪽 — 무엇으로 이어지는지 */}
                        <span style={{ display: 'flex', flexDirection: 'column', gap: 18, minWidth: 0 }}>
                          <span style={{ display: 'flex', alignItems: 'flex-end', gap: 14 }}>
                            <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
                              <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--brand)', letterSpacing: '.04em' }}>AI 예상</span>
                              <span style={{ font: '700 20px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', textWrap: 'pretty' }}>{r.sum}</span>
                            </span>
                            <button type="button" onClick={() => setEditing(ed ? null : name)} style={{
                              all: 'unset', cursor: 'pointer', flex: '0 0 auto',
                              font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)',
                              color: ed ? 'var(--brand)' : 'var(--text-muted)', textDecoration: 'underline'
                            }}>{ed ? '고치기 끝내기' : '숫자 고치기'}</button>
                          </span>

                          <span style={{ display: 'flex', flexDirection: 'column' }}>
                            {list.map((row, ci) => {
                              const key = name + '|' + row.id;
                              const inflow = row.dir === 'in';
                              return (
                                <span key={key} style={{
                                  display: 'flex', alignItems: 'center', gap: 16,
                                  padding: ed ? '9px 0' : '13px 0',
                                  borderTop: '1px solid ' + (ci ? 'var(--line-soft)' : 'var(--line-strong)')
                                }}>
                                  {ed ? (
                                    <>
                                      {row.mine ? (
                                        <input value={row.t} onChange={e => setRow(name, row.id, { t: e.target.value })}
                                          placeholder="무엇이 벌어지나요"
                                          style={{
                                            all: 'unset', boxSizing: 'border-box', flex: 1, minWidth: 0, padding: '7px 9px',
                                            background: 'var(--white)', border: '1px solid var(--line-strong)',
                                            font: 'var(--fw-regular) var(--fs-sm)/1.4 var(--font-ui)', color: 'var(--text-title)'
                                          }} />
                                      ) : (
                                        <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-regular) var(--fs-body)/1.4 var(--font-ui)', color: 'var(--text-body)' }}>{row.t}</span>
                                      )}
                                      <input value={row.when} onChange={e => setRow(name, row.id, { when: e.target.value })}
                                        style={{
                                          all: 'unset', boxSizing: 'border-box', width: 132, padding: '7px 9px',
                                          background: 'var(--white)', border: '1px solid var(--line-strong)',
                                          font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-title)'
                                        }} />
                                      <input value={row.v} onChange={e => setRow(name, row.id, { v: e.target.value })}
                                        style={{
                                          all: 'unset', boxSizing: 'border-box', width: 112, padding: '7px 9px', textAlign: 'right',
                                          background: 'var(--white)', border: '1px solid var(--line-strong)',
                                          font: 'var(--fw-bold) var(--fs-xs)/1.4 var(--font-num)', color: 'var(--text-title)'
                                        }} />
                                      <button type="button" onClick={() => dropRow(name, row.id)} title="이 줄 빼기" aria-label="이 줄 빼기" style={{
                                        all: 'unset', cursor: 'pointer', flex: '0 0 auto',
                                        width: 22, height: 22, borderRadius: 11,
                                        display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                                        background: '#D92D20', color: 'var(--white)',
                                        font: 'var(--fw-bold) 13px/1 var(--font-ui)'
                                      }}>−</button>
                                    </>
                                  ) : (
                                    <>
                                      <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-regular) var(--fs-body)/1.4 var(--font-ui)', color: 'var(--text-body)' }}>{row.t}</span>
                                      <span style={{ width: 132, textAlign: 'right', font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>{row.when}</span>
                                      <span style={{
                                        width: 138, textAlign: 'right', whiteSpace: 'nowrap',
                                        font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                                        color: inflow ? '#0E7A50' : '#D92D20'
                                      }}>{row.v}</span>
                                    </>
                                  )}
                                </span>
                              );
                            })}
                            <span style={{ borderTop: '1px solid var(--line-strong)' }} />
                          </span>

                          {ed ? (
                            <button type="button" onClick={() => addRow(name)} style={{
                              all: 'unset', cursor: 'pointer', alignSelf: 'flex-start',
                              font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--brand)'
                            }}>+ 빠진 영향 추가</button>
                          ) : (
                            <span style={{ font: 'var(--fw-regular) 11px/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                              내 POS · 계좌 거래 3,182건과 소상공인365 상권분석(망원1동 카페)으로 계산했어요.
                            </span>
                          )}
                        </span>

                        {/* 오른쪽 — 합계와 감안할 점 */}
                        <span style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
                          <span style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
                            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>합치면</span>
                            <span style={{
                              font: '700 30px/1.1 var(--font-num)', fontVariantNumeric: 'tabular-nums', letterSpacing: '-.01em',
                              color: r.net.startsWith('-') ? '#D92D20' : r.net.startsWith('+') ? '#0E7A50' : 'var(--text-muted)'
                            }}>{r.net}</span>
                            <span style={{ font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{r.netNote}</span>
                          </span>

                          <span style={{
                            display: 'flex', flexDirection: 'column', gap: 12,
                            paddingTop: 18, borderTop: '1px solid var(--line-strong)'
                          }}>
                            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.75 var(--font-ui)', color: 'var(--text-body)', textWrap: 'pretty' }}>{r.warn}</span>
                            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
                              단골 반응이나 직원 숙련도는 어떤 데이터에도 없어서, 동네 평균으로 계산한 값이에요.
                            </span>
                          </span>

                          {(r.with.length || r.vs.length) ? (
                            <span style={{ display: 'flex', flexDirection: 'column', gap: 9, paddingTop: 18, borderTop: '1px solid var(--line-strong)' }}>
                              {[['같이 배치하면 좋아요', r.with, '#0E7A50'], ['같이 배치하기 어려워요', r.vs, '#D92D20']].filter(x => x[1].length).map(([label, arr, c]) => (
                                <span key={label} style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                                  <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{label}</span>
                                  <span style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
                                    {arr.map(t2 => (
                                      <span key={t2} style={{
                                        padding: '5px 9px', background: 'var(--white)', border: '1px solid ' + c,
                                        font: 'var(--fw-bold) 11px/1.4 var(--font-ui)', color: c, whiteSpace: 'nowrap'
                                      }}>#{t2}</span>
                                    ))}
                                  </span>
                                </span>
                              ))}
                            </span>
                          ) : null}
                        </span>
                      </div>
                    );
                  })() : null}
                  </React.Fragment>
                );
              })}
              <span style={{ borderTop: '1px solid var(--line)' }} />
            </div>
          </div>

        </div>

      </div>
    );
  };

  /* 3. 유형 고르기 */
  /* 3. 기간 정하기 — 고른 카드를 언제 할지 */
  const WHEN_MONTHS = prototypeWindow.SIM_MONTHS;

  prototypeWindow.SimWhen = function SimWhen({ onNext, onBack, picked, spans, plans, autos, onDraftChange }) {
    const CARDS = picked && picked.length ? picked : ['직원 채용', '광고비 집행', '커피머신 구매'];
    /* 카드마다 몇 달 할지를 먼저 정하고, 시작 달은 여러 번 고를 수 있습니다 */
    const [plan, setPlan] = React.useState(() =>
      Object.fromEntries(CARDS.map((n, k) => {
        if (plans?.[n]) return [n, structuredClone(plans[n])];
        const sp = spans && spans[n];
        return [n, sp ? { starts: [sp[0]], len: Math.max(1, sp[1] - sp[0] + 1) } : { starts: [2 + (k % 6)], len: 1 }];
      })));
    const [auto, setAuto] = React.useState(() => Object.fromEntries(CARDS.filter(n => autos && Object.hasOwn(autos, n)).map(n => [n, autos[n]])));
    const maxLen = p => 12 - (p.starts.length ? Math.max.apply(null, p.starts) : 0);
    const endOf = (m, len) => Math.min(11, m + len - 1);
    const toggleStart = (n, m) => setPlan(s2 => {
      const p = s2[n];
      const has = p.starts.includes(m);
      const starts = has ? p.starts.filter(x => x !== m) : p.starts.concat(m).sort((x, y) => x - y);
      return { ...s2, [n]: { starts, len: Math.min(p.len, starts.length ? 12 - Math.max.apply(null, starts) : 12) } };
    });
    const bumpLen = (n, d) => setPlan(s2 => {
      const p = s2[n];
      return { ...s2, [n]: { ...p, len: Math.max(1, Math.min(maxLen(p), p.len + d)) } };
    });
    const toggleAuto = n => setAuto(a => ({ ...a, [n]: !a[n] }));
    const fixed = CARDS.filter(n => !auto[n] && plan[n].starts.length);
    const span = Object.fromEntries(CARDS.map(n => {
      const p = plan[n];
      if (!p.starts.length) return [n, [2, 2]];
      return [n, [p.starts[0], endOf(p.starts[p.starts.length - 1], p.len)]];
    }));
    React.useEffect(() => { onDraftChange?.(span, auto, plan); }, [plan, auto]);

    /* 시작 달 — 여러 달을 골라 같은 기간으로 반복할 수 있습니다 */
    const renderStartRail = ({ n, disabled }) => {
      const p = plan[n];
      const covered = mk => p.starts.some(st => mk >= st && mk <= endOf(st, p.len));
      return (
        <span style={{ display: 'flex', flexDirection: 'column', gap: 4, opacity: disabled ? 0.35 : 1 }}>
          <span style={{ display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', gap: 2 }}>
            {WHEN_MONTHS.map((m, mk) => {
              const si = p.starts.indexOf(mk);
              const isStart = si > -1;
              const inRange = covered(mk);
              const tooLate = mk + p.len > 12;
              const SHADES = ['#171514', '#4A4441', '#7C746F', '#ADA49D'];
              return (
                <button type="button" key={m} disabled={disabled || (tooLate && !isStart)} onClick={() => toggleStart(n, mk)} aria-label={m + ' 시작'} style={{
                  all: 'unset', cursor: disabled || (tooLate && !isStart) ? 'default' : 'pointer', boxSizing: 'border-box',
                  height: 26, display: 'flex', alignItems: 'center', justifyContent: 'center',
                  background: isStart ? SHADES[si % SHADES.length] : inRange ? 'var(--ink-200, #E4E0D8)' : 'var(--ivory-100)',
                  color: isStart ? (si % 4 === 3 ? 'var(--ink-900)' : 'var(--white)') : tooLate ? 'var(--ink-300)' : 'var(--text-muted)',
                  font: 'var(--fw-' + (inRange ? 'bold' : 'regular') + ') 10px/1 var(--font-num)',
                  transition: 'background .16s, color .16s'
                }}>{m.replace('월', '')}</button>
              );
            })}
          </span>
        </span>
      );
    };

    /* 몇 달 할지 — 빼기·더하기로 정합니다 */
    const renderLenStepper = ({ n, disabled }) => {
      const p = plan[n], lim = maxLen(p);
      const btn = (label, d, off) => (
        <button type="button" disabled={disabled || off} onClick={() => bumpLen(n, d)}
          aria-label={n + (d < 0 ? ' 기간 줄이기' : ' 기간 늘리기')} style={{
            all: 'unset', cursor: disabled || off ? 'default' : 'pointer', boxSizing: 'border-box',
            width: 32, height: 32, display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
            border: '1px solid ' + (off ? 'var(--line)' : 'var(--line-strong)'),
            color: off ? 'var(--ink-300)' : 'var(--text-title)',
            font: 'var(--fw-bold) 15px/1 var(--font-ui)'
          }}>{label}</button>
      );
      return (
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8, opacity: disabled ? 0.35 : 1 }}>
          {btn('−', -1, p.len <= 1)}
          <span style={{
            minWidth: 56, textAlign: 'center', whiteSpace: 'nowrap',
            font: 'var(--fw-bold) 15px/1 var(--font-num)', color: 'var(--text-title)'
          }}>{p.len}달</span>
          {btn('+', 1, p.len >= lim)}
        </span>
      );
    };

    return (
      <div style={{ flex: 1, minWidth: 0, minHeight: 0, display: 'flex', flexDirection: 'column', gap: 20 }}>
        <div className="simulation-heading" style={{ flex: '0 0 auto', display: 'flex', alignItems: 'flex-end', gap: 16 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6 }}>
            <SimStepBar at={1} />
            <span style={{ font: '700 24px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', paddingTop: 10 }}>
              언제부터 몇 달 하실 건지 정해주세요
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
먼저 몇 달 할지 정하고, 시작 달을 고르세요. 시작 달은 여러 번 고를 수 있어요.
            </span>
          </span>
          <span style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <Button variant="secondary" size="lg" icon="‹" onClick={onBack}>이전</Button>
            <Button variant="primary" size="lg" trailing="›" onClick={() => onNext && onNext(span, auto, plan)}>카드 배치하러 가기</Button>
          </span>
        </div>

        {/* 위 달력 — 정한 기간이 한눈에 */}
        <div style={{
          flex: '0 0 auto', display: 'flex', flexDirection: 'column', gap: 10,
          padding: '18px 20px 16px', background: 'var(--bg-app)',
          borderBottom: '1px solid var(--line-strong)'
        }}>
          <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
            <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)', color: 'var(--text-title)' }}>앞으로 1년</span>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
              기간을 정한 카드 {fixed.length}장 · 맡긴 카드 {CARDS.length - fixed.length}장
            </span>
          </span>

          <span style={{ display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', gap: 2 }}>
            {WHEN_MONTHS.map((m, k) => (
              <span key={m} style={{
                textAlign: 'center', padding: '5px 0',
                font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)',
                borderLeft: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)'),
                borderRight: k === 11 ? '1px solid var(--line)' : 'none'
              }}>{m}</span>
            ))}
          </span>

          <span style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
            {fixed.length === 0 ? (
              <span style={{ padding: '14px 0', textAlign: 'center', font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--ink-300)' }}>
                모든 카드를 앞서가게에 맡겼어요.
              </span>
            ) : fixed.map(n => {
              const p = plan[n];
              return (
                <span key={n} style={{ position: 'relative', display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', gap: 2, height: 26 }}>
                  {WHEN_MONTHS.map((m, k) => (
                    <span key={m} style={{ borderLeft: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)'), borderRight: k === 11 ? '1px solid var(--line)' : 'none' }} />
                  ))}
                  {p.starts.map((st, si) => {
                    const len = endOf(st, p.len) - st + 1;
                    const SHADES = ['#171514', '#4A4441', '#7C746F', '#ADA49D'];
                    return (
                      <span key={st} style={{
                        position: 'absolute', top: 2, bottom: 2,
                        left: 'calc(' + (st / 12) * 100 + '% + 2px)',
                        width: 'calc(' + (len / 12) * 100 + '% - 4px)',
                        display: 'flex', alignItems: 'center', gap: 6, padding: '0 8px', boxSizing: 'border-box',
                        background: SHADES[si % SHADES.length],
                        color: si % 4 === 3 ? 'var(--ink-900)' : 'var(--white)',
                        boxShadow: '0 0 0 1.5px var(--white)',
                        transition: 'left .2s cubic-bezier(.2,.8,.2,1), width .2s cubic-bezier(.2,.8,.2,1)'
                      }}>
                        <span style={{
                          flex: 1, minWidth: 0, font: 'var(--fw-bold) 9px/1.3 var(--font-ui)',
                          overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap'
                        }}>{n}</span>
                        <span style={{ flex: '0 0 auto', font: 'var(--fw-bold) 9px/1.3 var(--font-num)', opacity: .75 }}>{len}달</span>
                      </span>
                    );
                  })}
                </span>
              );
            })}
          </span>
        </div>

        {/* 카드별 시작 달과 기간 */}
        <div className="simulation-period-list" style={{
          maxHeight: 320, overflowY: 'auto', scrollbarGutter: 'stable',
          display: 'flex', flexDirection: 'column', paddingRight: 4
        }}>
          <span className="simulation-period-header" style={{
            position: 'sticky', top: 0, zIndex: 5, background: 'var(--bg-app)',
            display: 'flex', alignItems: 'center', gap: 16, padding: '0 2px 9px',
            font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)'
          }}>
            <span style={{ flex: 1, paddingLeft: 10 }}>카드</span>
            <span style={{ width: 148, flex: '0 0 auto', paddingLeft: 16, borderLeft: '1px solid var(--line)' }}>몇 달 할까요</span>
            <span style={{ width: 300, flex: '0 0 auto', paddingLeft: 16, borderLeft: '1px solid var(--line)' }}>시작 달 · 여러 번 고를 수 있어요</span>
            <span style={{ width: 150, flex: '0 0 auto', paddingLeft: 16, borderLeft: '1px solid var(--line)' }}>시작 달 맡기기</span>
          </span>
          {CARDS.map((n, k) => {
            const off = !!auto[n];
            const p = plan[n];
            return (
              <span className="simulation-period-row" key={n} style={{
                display: 'flex', alignItems: 'center', gap: 16, padding: '14px 2px',
                borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
              }}>
                <span style={{ flex: 1, minWidth: 0, display: 'flex', alignItems: 'center', gap: 10, opacity: off ? 0.45 : 1 }}>
                  <span style={{
                    width: 30, height: 30, flex: '0 0 auto', display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                    border: '1px solid var(--line)', color: 'var(--text-body)'
                  }}>{prototypeWindow.lineIcon('box', 16)}</span>
                  <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{n}</span>
                </span>

                <span style={{ width: 148, flex: '0 0 auto', paddingLeft: 16, borderLeft: '1px solid var(--line-soft)' }}>
                  {renderLenStepper({ n: n, disabled: false })}
                </span>
                <span style={{
                  width: 300, flex: '0 0 auto', paddingLeft: 16, borderLeft: '1px solid var(--line-soft)',
                  position: 'relative'
                }}>
                  <span style={{ display: 'block', opacity: off ? 0.32 : 1, pointerEvents: off ? 'none' : 'auto' }}>
                    {renderStartRail({ n: n, disabled: off })}
                  </span>
                  {off ? (
                    <span style={{
                      position: 'absolute', left: 16, right: 0, top: '50%', transform: 'translateY(-50%)',
                      display: 'flex', alignItems: 'center', gap: 7, pointerEvents: 'none'
                    }}>
                      <span style={{
                        display: 'inline-flex', alignItems: 'center', gap: 6, boxSizing: 'border-box',
                        padding: '6px 11px', borderRadius: 999, background: 'var(--ink-200)',
                        border: '1px solid var(--line)', color: 'var(--text-body)',
                        font: 'var(--fw-bold) 11px/1 var(--font-ui)', whiteSpace: 'nowrap'
                      }}>시작 달은 상관없어요</span>
                      <span style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>
                        AI가 가장 좋은 달을 골라드려요
                      </span>
                    </span>
                  ) : null}
                </span>

                <span style={{
                  width: 150, flex: '0 0 auto', display: 'flex', justifyContent: 'flex-start',
                  paddingLeft: 16, borderLeft: '1px solid var(--line-soft)'
                }}>
                  <button type="button" onClick={() => toggleAuto(n)} style={{
                    all: 'unset', cursor: 'pointer', display: 'inline-flex', alignItems: 'center', gap: 7
                  }}>
                    <span style={{
                      width: 16, height: 16, flex: '0 0 auto', borderRadius: 3, boxSizing: 'border-box',
                      display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                      background: off ? 'var(--ink-900)' : 'transparent',
                      border: '1px solid ' + (off ? 'var(--ink-900)' : 'var(--line-strong)'),
                      color: 'var(--white)', font: 'var(--fw-bold) 9px/1 var(--font-ui)'
                    }}>{off ? '✓' : ''}</span>
                    <span style={{
                      font: 'var(--fw-' + (off ? 'bold' : 'regular') + ') var(--fs-xs)/1.4 var(--font-ui)',
                      color: off ? 'var(--text-title)' : 'var(--text-muted)', whiteSpace: 'nowrap'
                    }}>알아서 정해주세요</span>
                  </button>
                </span>
              </span>
            );
          })}
          <span style={{ borderTop: '1px solid var(--line)' }} />
        </div>
      </div>
    );
  };

  /* 4. 카드 배치하기 — 왼쪽 카드 목록 · 오른쪽 타임라인과 잔액 */
  prototypeWindow.PLACE_FLOORS = { 안정형: 833, 균형형: 478, 성장형: 0, '지키기형': 0, '최고 매출형': 0 };
  /* 지금 목표로 삼은 계획 이름 — 화면마다 같은 이름을 씁니다 */
  /* 받침에 따라 을/를, 은/는 을 골라줍니다 */
  prototypeWindow.withParticle = function (word, pair) {
    const c = word.charCodeAt(word.length - 1);
    const hasJong = c >= 0xac00 && c <= 0xd7a3 && (c - 0xac00) % 28 !== 0;
    return word + (hasJong ? pair[0] : pair[1]);
  };
  /* 목표 계획의 지표 — 카드 배치에서 계산합니다 */
  prototypeWindow.activePlanStats = function () {
    const st = prototypeWindow.simPlanStats && prototypeWindow.simPlanStats(prototypeWindow.ACTIVE_PLAN_CARDS);
    return st || { low: 0, lowM: 0, end: 0, gain: 0 };
  };

  prototypeWindow.SimPlace = function SimPlace({ onNext, onBack, picked, spans, plans, autos, amounts, placement, placementSource = {}, inputVersion = 0, onPlacementChange, draftName, onManageDraft, type = '지키기형', pct = 30, onType, onRipples, executionBlocked = false, executionStatus }) {
    const CARDS = picked && picked.length ? picked : ['직원 채용', '광고비 집행', '커피머신 구매'];
    const [mode, setMode] = React.useState(type === '최고 매출형' ? '최고 매출형' : '지키기형');
    /* 지키기형은 달마다 매출의 pct%가 목표선 — 최고 매출형은 마이너스만 막습니다 */
    const SALES = prototypeWindow.SALES_M;
    const keepMode = mode !== '최고 매출형';
    const TGT = SALES.map(v => (keepMode ? Math.round(v * (pct || 30) / 100) : 0));
    const FLOOR = Math.round(TGT.reduce((s2, v) => s2 + v, 0) / 12);
    const BASE = [1000, 1080, 1110, 1150, 1120, 1220, 1140, 1230, 930, 1010, 1090, 1160];
    const COST = amounts || prototypeWindow.SIM_MONEY;
    const LIFT = prototypeWindow.SIM_EFFECT;

    /* 첫 회차를 옮기면 나머지 회차도 같은 간격으로 따라옵니다 */
    const runsOf = (sp, n) => prototypeWindow.simRuns(sp, plans, n);
    /* 회차 사이의 빈 달에는 그 카드가 돌지 않습니다 */
    const inRun = (n, m) => runsOf(SPAN, n).some(([ra, rb]) => m >= ra && m <= rb);
    const initial = () => spans || Object.fromEntries(CARDS.map((n, k) => [n, [2 + (k % 6), 3 + (k % 6)]]));
    const [restoredPlacement] = React.useState(() => reconcilePlacement(CARDS, initial(), placementSource, prototypeWindow.ripConfig(CARDS), placement));
    const [layout, dispatchLayout] = React.useReducer(layoutHistory, null, () => createLayoutHistory({ span: restoredPlacement.span, locks: restoredPlacement.locks }));
    const { span, locks } = layout.present;
    const { past, future, memos: saves, activeMemoId: vAct } = layout;
    const setSpan = value => dispatchLayout({ type: 'change', layout: { span: value, locks } });
    const [drag, setDrag] = React.useState(null);
    const timeline = React.useRef(null);
    const keyboardTarget = React.useRef(null);
    React.useLayoutEffect(() => {
      const target = keyboardTarget.current;
      if (!target) return;
      const button = Array.from(timeline.current?.querySelectorAll('[data-placement-card]') || []).find(el => el.dataset.placementCard === target);
      if (button) { button.focus(); button.scrollIntoView?.({ block: 'nearest', inline: 'nearest' }); keyboardTarget.current = null; }
    }, [span]);
    const [sel, setSel] = React.useState(CARDS[0]);
    const [busy, setBusy] = React.useState(false);
    const [tip, setTip] = React.useState(null);
    const [ripOpen, setRipOpen] = React.useState(0);
    const [ripModal, setRipModal] = React.useState(null);
    const [hover, setHover] = React.useState(null);
    const [confirm, setConfirm] = React.useState(false);
    /* 카드가 많으면 스크롤 대신 페이지로 나눠서 보여줍니다 */
    const PER = 6;
    const pages = Math.max(1, Math.ceil(CARDS.length / PER));
    const [page, setPage] = React.useState(0);
    const pg = Math.min(page, pages - 1);
    const shown = pages > 1 ? CARDS.slice(pg * PER, pg * PER + PER) : CARDS;
    const goPage = p => {
      const np = Math.max(0, Math.min(pages - 1, p));
      setPage(np);
      setTip(null);
      const first = CARDS[np * PER];
      if (first) setSel(first);
    };
    const undo = () => dispatchLayout({ type: 'undo' });
    const redo = () => dispatchLayout({ type: 'redo' });
    const move = (n, to) => {
      if (locks[n]) return;
      setNote(null);
      const [a, b] = span[n], w = b - a;
      const na = Math.max(0, Math.min(11 - w, to));
      setSpan({ ...span, [n]: [na, na + w] });
    };
    const toggleLock = n => dispatchLayout({ type: 'change', layout: { span, locks: { ...locks, [n]: !locks[n] } } });

    /* 나비효과 — 항목마다 비율(%)과 기간(달)을 사장님이 정합니다 */
    const [rip, setRip] = React.useState(() => restoredPlacement.rip);
    React.useEffect(() => { onPlacementChange?.({ span, locks, rip }); }, [span, locks, rip]);
    const editRip = (n, side, patch) => setRip(v => {
      const cur = prototypeWindow.ripCfgOf(n, v);
      const next = side === 'on'
        ? Object.assign({}, cur, patch)
        : Object.assign({}, cur, { [side]: Object.assign({}, cur[side], patch) });
      return Object.assign({}, v, { [n]: next });
    });
    const ripOnOf = n => !!prototypeWindow.ripCfgOf(n, rip).on;
    React.useEffect(() => { if (onRipples) onRipples(rip); }, [rip]);

    const balance = React.useCallback(sp => {
      const out = BASE.slice();
      CARDS.forEach(n => {
        const c = COST[n] != null ? COST[n] : -150;
        runsOf(sp, n).forEach(([a, b]) => { for (let m = a; m <= b; m++) out[m] += c; });
        const d = prototypeWindow.ripDeltas(sp, plans, n, rip);
        for (let m = 0; m < 12; m++) out[m] += d[m];
      });
      return out;
    }, [CARDS.join(), rip, COST, plans]);

    const curve = React.useMemo(() => balance(span), [span, balance]);
    const low = Math.min(...curve);
    const lowM = curve.indexOf(low);
    const breaks = curve.filter((v, m) => v < TGT[m]).length;
    /* 0을 기준으로 위아래로 그립니다 — 마이너스 달이 아래로 내려가게 */
    const chTop = Math.max(...curve, FLOOR, 0) * 1.14;
    const chBot = Math.min(...curve, 0) * 1.14;
    const chSpan = (chTop - chBot) || 1;
    const H_CH = 152;
    const zeroY = ((chTop - 0) / chSpan) * H_CH;
    const maxV = chTop;

    /* 가장 적게 남는 달을 최대한 두껍게 — 기준선 위반은 크게 감점 */
    const [note, setNote] = React.useState(null);
    const scoreOf = (sp, floor) => {
      const c = balance(sp);
      const under = c.reduce((sum, v) => sum + Math.max(0, floor - v), 0);
      return under * 1000 - Math.min(...c) - c[11] / 100;
    };
    const rearrange = (floor = FLOOR) => {
      setBusy(true);
      setNote(null);
      setTimeout(() => {
        const free = CARDS.filter(n => !locks[n]);
        const current = scoreOf(span, floor);
        let best = span, bestScore = current;
        for (let t = 0; t < 400; t++) {
          const trial = { ...span };
          free.forEach(n => {
            const [a, b] = span[n], w = b - a;
            const na = Math.floor(Math.random() * (12 - w));
            trial[n] = [na, na + w];
          });
          const sc = scoreOf(trial, floor);
          if (sc < bestScore) { bestScore = sc; best = trial; }
        }
        if (bestScore < current) { setSpan(best); }
        setBusy(false);
      }, 900);
    };

    const save = () => dispatchLayout({ type: 'save', basis: String(inputVersion) });
    const restore = sv => dispatchLayout({ type: 'restore', id: sv.id, validate: value => validPreviewLayout(value, CARDS, initial(), plans) });

    const lockCount = CARDS.filter(n => locks[n]).length;

    /* 기간이 겹치지 않는 카드는 한 줄에 나란히 놓아 줄 수를 줄입니다 */
    const LANE_CAP = 6;
    const [openLanes, setOpenLanes] = React.useState(false);
    /* 추천 두 안 — 유형 정하기에서 고른 기준을 그대로 씁니다 */
    const shortOf = c => c.reduce((s2, v, m) => s2 + Math.max(0, TGT[m] - v), 0);
    const REC_DEFS = [
      ['지키기형', '매출의 ' + (pct || 30) + '%를 최대한 남기게',
        c => shortOf(c) * 100 - Math.min.apply(null, c)],
      ['최고 매출형', '1년 매출이 가장 많아지게',
        (c, st) => Math.max(0, -Math.min.apply(null, c)) * 5000 - c.reduce((s2, v) => s2 + v, 0) + st * 40]
    ];
    const RECS = React.useMemo(() => {
      const base = initial();
      const WID = Object.fromEntries(CARDS.map(n => [n, prototypeWindow.simRunLen(base, plans, n) - 1]));
      /* 고정한 카드는 지금 자리를 그대로 지킵니다 */
      const pinned = Object.fromEntries(CARDS.filter(n => locks[n]).map(n => [n, [span[n][0], span[n][0] + WID[n]]]));
      const scoreWith = (sp, obj) => {
        const c2 = balance(sp);
        const st = CARDS.reduce((s2, n) => s2 + sp[n][0], 0) / CARDS.length;
        return obj(c2, st);
      };
      return REC_DEFS.map(([key, why, obj]) => {
        /* 카드마다 12칸을 모두 시험해 더 나은 자리로 옮기고, 나아지지 않을 때까지 반복합니다 */
        let best = Object.fromEntries(CARDS.map(n => [n, pinned[n] ? pinned[n].slice() : [0, WID[n]]]));
        let bestScore = scoreWith(best, obj);
        for (let pass = 0; pass < 6; pass++) {
          let moved = false;
          CARDS.forEach(n => {
            if (pinned[n]) return;
            for (let m = 0; m + WID[n] < 12; m++) {
              if (m === best[n][0]) continue;
              const trial = Object.assign({}, best, { [n]: [m, m + WID[n]] });
              const sc = scoreWith(trial, obj);
              if (sc < bestScore - 1e-9) { best = trial; bestScore = sc; moved = true; }
            }
          });
          if (!moved) break;
        }
        const c = balance(best);
        const lo = Math.min.apply(null, c);
        return { key, why, span: best, curve: c, low: lo, lowM: c.indexOf(lo), end: c[11],
          kept: c.filter((v, m) => v >= TGT[m]).length, sum: c.reduce((s2, v) => s2 + v, 0) };
      });
    }, [CARDS.join(), pct, mode, rip, locks, CARDS.map(n => span[n][0]).join(',')]);
    const [recPick, setRecPick] = React.useState(null);
    /* 추천 배치로 갈아탈 때 — 계산하는 동안 보여주는 화면 */
    const [recLoad, setRecLoad] = React.useState(null);
    const [loadStep, setLoadStep] = React.useState(0);
    /* 아래에서 무엇을 바꾸면 추천이 다시 계산됩니다 — 그 순간을 짧게 알려줍니다 */
    const [recFresh, setRecFresh] = React.useState(false);
    const recSigRef = React.useRef(null);
    const recSig = JSON.stringify([CARDS.map(n => span[n][0]), locks, rip, pct, mode]);
    React.useEffect(() => {
      if (recSigRef.current === null) { recSigRef.current = recSig; return; }
      if (recSigRef.current === recSig) return;
      recSigRef.current = recSig;
      /* 손을 멈춘 뒤에만 조용히 한 번 알려줍니다 */
      const t0 = setTimeout(() => setRecFresh(true), 650);
      const t = setTimeout(() => setRecFresh(false), 2350);
      return () => { clearTimeout(t0); clearTimeout(t); };
    }, [recSig]);
    const aiSpan = recPick != null ? RECS[recPick].span : null;
    const applyRec = i => {
      setRecPick(i);
      setSpan(Object.assign({}, RECS[i].span));
      setMode(RECS[i].key);
      if (onType) onType(RECS[i].key);
    };
    React.useEffect(() => {
      if (!recLoad) return;
      setLoadStep(0);
      const t1 = setTimeout(() => setLoadStep(1), 620);
      const t2 = setTimeout(() => setLoadStep(2), 1240);
      const t3 = setTimeout(() => { applyRec(recLoad.i); setRecLoad(null); }, 1980);
      return () => { clearTimeout(t1); clearTimeout(t2); clearTimeout(t3); };
    }, [recLoad]);
    const diffCount = aiSpan ? CARDS.filter(n => span[n][0] !== aiSpan[n][0]).length : 0;

    /* 추천안 미리보기 — 12칸 미니 간트 */
    const MiniGantt = ({ sp, height = 7, gap = 3, dark }) => (
      <span style={{ display: 'flex', flexDirection: 'column', gap: gap }}>
        {CARDS.slice(0, 6).map(n => {
          const runs = prototypeWindow.simRuns(sp, plans, n);
          return (
            <span key={n} style={{ position: 'relative', display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', height: height, borderRadius: 2, background: dark ? 'rgba(255,255,255,.18)' : '#F4F5F7' }}>
              {runs.map(([a, b], ri) => (
                <span key={ri} style={{
                  position: 'absolute', top: 0, bottom: 0, borderRadius: 2,
                  left: (a / 12) * 100 + '%', width: ((b - a + 1) / 12) * 100 + '%',
                  background: dark
                    ? ['#FFFFFF', '#DDE1E7', '#C2C7CF', '#A4AAB4'][ri % 4]
                    : ['#171514', '#3E4450', '#6B717C', '#A4AAB4'][ri % 4]
                }} />
              ))}
            </span>
          );
        })}
      </span>
    );

    const RecStat = ({ r }) => (
      <span style={{ display: 'flex', flexDirection: 'column' }}>
        {[
          ['가장 적은 잔액', (r.low > 0 ? '+' : '') + r.low.toLocaleString() + '만원 · ' + WHEN_MONTHS[r.lowM], r.low < r.floor],
          ['남기려던 만큼 남은 달', r.kept + ' / 12개월', r.kept < 12],
          ['1년 합계', r.sum.toLocaleString() + '만원', false]
        ].map(([k, v, bad], idx) => (
          <span key={k} style={{
            display: 'flex', alignItems: 'baseline', gap: 10, padding: '7px 0',
            borderTop: '1px solid ' + (idx ? 'var(--line-soft)' : 'var(--line)')
          }}>
            <span style={{ flex: 1, font: 'var(--fw-regular) var(--fs-xs)/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
            <span style={{
              font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
              color: bad ? '#D92D20' : 'var(--text-title)'
            }}>{v}</span>
          </span>
        ))}
      </span>
    );

    const lanes = React.useMemo(() => {
      const rows = [];
      CARDS.slice()
        .sort((x, y) => (span[x][0] - span[y][0]) || (span[x][1] - span[y][1]))
        .forEach(n => {
          let row = rows.find(r => r.every(m => span[n][1] < span[m][0] || span[n][0] > span[m][1]));
          if (!row) { row = []; rows.push(row); }
          row.push(n);
        });
      return rows;
    }, [span, CARDS.join()]);
    const laneShown = openLanes ? lanes : lanes.slice(0, LANE_CAP);
    const hiddenCards = lanes.slice(LANE_CAP).reduce((a, l) => a + l.length, 0);

    /* 나비효과 — 누른 카드 바로 위에 뜨는 흐름 박스 */
    return (
      <div style={{ flex: 1, minWidth: 0, minHeight: 0, display: 'flex', flexDirection: 'column', gap: 16 }}>
        {/* 추천 배치를 계산하는 동안 — 카드가 돌며 자리를 찾는 화면 */}
        {recLoad ? (
          <span style={{
            position: 'fixed', inset: 0, zIndex: 420, background: 'rgba(12,11,10,.72)',
            display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 24,
            animation: 'lfFlip .2s ease both'
          }}>
            <span style={{
              width: 420, boxSizing: 'border-box', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 26,
              padding: '38px 32px 30px', background: 'var(--white)', borderRadius: 24,
              boxShadow: '0 28px 70px rgba(0,0,0,.34)', animation: 'lfRise .26s cubic-bezier(.22,.8,.2,1) both'
            }}>
              {/* 3D 무대 — 원판이 돌고 그 위에서 카드가 떠 있습니다 */}
              <span style={{
                position: 'relative', width: 200, height: 150, flex: '0 0 auto',
                perspective: '620px', display: 'block'
              }}>
                <span aria-hidden="true" style={{
                  position: 'absolute', left: '50%', top: '52%', width: 190, height: 190, marginLeft: -95, marginTop: -95,
                  borderRadius: 999, background: 'radial-gradient(circle, rgba(250,225,0,.55) 0%, rgba(250,225,0,0) 66%)',
                  animation: 'lfGlowPulse 1.6s ease-in-out infinite'
                }} />
                <span aria-hidden="true" style={{
                  position: 'absolute', left: '50%', top: '58%', width: 168, height: 168, marginLeft: -84, marginTop: -84,
                  borderRadius: 999, border: '2px dashed rgba(23,21,20,.16)',
                  transformStyle: 'preserve-3d', animation: 'lfDisc 2.6s linear infinite'
                }} />
                <span aria-hidden="true" style={{
                  position: 'absolute', left: '50%', top: '58%', width: 118, height: 118, marginLeft: -59, marginTop: -59,
                  borderRadius: 999, border: '2px solid rgba(23,21,20,.1)', borderTopColor: '#FAE100', borderRightColor: '#FAE100',
                  transformStyle: 'preserve-3d', animation: 'lfOrbit 1.5s linear infinite'
                }} />
                {/* 떠 있는 카드 세 장 */}
                {[
                  [0, 0, 'var(--ink-900)', 'var(--white)'],
                  [-34, 20, '#3E4450', 'var(--white)'],
                  [34, 34, '#FAE100', '#4A3E00']
                ].map(([dx, dy, bg, fg], k) => (
                  <span key={k} style={{
                    position: 'absolute', left: '50%', top: '40%', width: 84, height: 26, marginLeft: -42,
                    transform: 'translate(' + dx + 'px,' + dy + 'px)',
                    transformStyle: 'preserve-3d'
                  }}>
                    <span style={{
                      display: 'flex', alignItems: 'center', justifyContent: 'center',
                      width: '100%', height: '100%', borderRadius: 8, boxSizing: 'border-box',
                      background: bg, color: fg, font: 'var(--fw-bold) 10px/1 var(--font-ui)',
                      boxShadow: '0 8px 16px rgba(23,21,20,.22)',
                      animation: 'lfFloatCard ' + (1.5 + k * 0.24) + 's ease-in-out ' + (k * 0.18) + 's infinite'
                    }}>카드</span>
                  </span>
                ))}
                {/* 아래에서 파도치는 잔액 막대 */}
                <span aria-hidden="true" style={{
                  position: 'absolute', left: 22, right: 22, bottom: 0, height: 26,
                  display: 'flex', alignItems: 'flex-end', gap: 4
                }}>
                  {Array.from({ length: 12 }).map((_, k) => (
                    <span key={k} style={{
                      flex: 1, height: '100%', borderRadius: 3, transformOrigin: 'bottom',
                      background: k % 4 === 0 ? '#FAE100' : '#DFE2E7',
                      animation: 'lfWave 1.1s ease-in-out ' + (k * 0.07) + 's infinite'
                    }} />
                  ))}
                </span>
              </span>

              <span style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8, textAlign: 'center' }}>
                <span style={{ font: '700 19px/1.4 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>
                  {recLoad.key}에 맞춰 배치 중
                </span>
                <span key={loadStep} style={{
                  font: 'var(--fw-regular) 13px/1.6 var(--font-ui)', color: 'var(--text-muted)',
                  animation: 'lfStep .26s ease both'
                }}>
                  {['카드 순서를 바꿔보는 중이에요', '달마다 남는 돈을 계산하는 중이에요', '가장 좋은 배치를 고르는 중이에요'][loadStep]}
                </span>
              </span>

              {/* 진행 단계 */}
              <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                {[0, 1, 2].map(k => (
                  <span key={k} style={{
                    width: k === loadStep ? 26 : 8, height: 8, borderRadius: 999,
                    background: k <= loadStep ? 'var(--ink-900)' : '#E4E6EA',
                    transition: 'width .3s cubic-bezier(.2,.8,.2,1), background .3s'
                  }} />
                ))}
              </span>
            </span>
          </span>
        ) : null}

        {confirm ? (
          <PrototypeDialog label="이 배치로 결과를 볼까요?" onClose={() => setConfirm(false)} style={{
            position: 'fixed', inset: 0, zIndex: 200, background: 'var(--scrim)',
            display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 24
          }}>
            <span onClick={e => e.stopPropagation()} style={{
              width: 460, boxSizing: 'border-box', display: 'flex', flexDirection: 'column', gap: 20,
              padding: '28px 28px 24px', background: 'var(--white)', borderRadius: 20,
              boxShadow: '0 24px 60px rgba(23,21,20,.22)',
              animation: 'lfRise .24s cubic-bezier(.22,.8,.2,1) both', textAlign: 'left'
            }}>
              <span style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
                <PrototypeDialogTitle style={{ margin: 0,  font: '700 21px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>이 배치로 결과를 볼까요?</PrototypeDialogTitle>
                <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.65 var(--font-ui)', color: 'var(--text-muted)' }}>
                  지금 화면의 배치로 앞으로 1년을 계산해요. 결과를 본 뒤에도 다시 돌아와 바꿀 수 있어요.
                </span>
              </span>

              <span style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: '18px 20px', background: '#F4F5F7', borderRadius: 14 }}>
                {[
                  ['가장 적은 잔액', (low > 0 ? '+' : '') + low.toLocaleString() + '만원 · ' + WHEN_MONTHS[lowM], breaks > 0],
                  [keepMode ? '매출의 ' + (pct || 30) + '% 남기기' : '마이너스만 막기', breaks > 0 ? breaks + '개월 부족' : '12개월 모두 지킴', breaks > 0],
                  ['1년 뒤 잔액', '+' + curve[11].toLocaleString() + '만원', false],
                  ['카드', CARDS.length + '장 · 고정 ' + lockCount + '장', false]
                ].map(([k, v, bad]) => (
                  <span key={k} style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
                    <span style={{ flex: 1, font: 'var(--fw-regular) var(--fs-xs)/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                    <span style={{
                      font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                      color: bad ? '#D92D20' : 'var(--text-title)'
                    }}>{v}</span>
                  </span>
                ))}
              </span>

              <span style={{ display: 'flex', gap: 8 }}>
                <Button variant="secondary" size="lg" full onClick={() => setConfirm(false)}>더 손보기</Button>
                <Button variant="primary" size="lg" full disabled={executionBlocked} onClick={() => { setConfirm(false); onNext && onNext(); }}>이 배치로 확정</Button>
              </span>
            </span>
          </PrototypeDialog>
        ) : null}

        {/* 머리 — 단계 · 제목 · 다음 */}
        <div className="simulation-heading" style={{ flex: '0 0 auto', display: 'flex', alignItems: 'flex-end', gap: 16 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 8 }}>
            <SimStepBar at={3} />
            <span style={{ font: '700 25px/1.3 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.02em', paddingTop: 8 }}>
              카드를 옮기며 1년을 맞춰보세요
            </span>
          </span>
          <span style={{ display: 'flex', alignItems: 'center', gap: 10, flex: '0 0 auto' }}>
            {onManageDraft && <Button variant="secondary" size="sm" onClick={onManageDraft}>초안 관리</Button>}
            <Button variant="secondary" size="lg" icon="‹" onClick={onBack}>이전</Button>
            <Button variant="primary" size="lg" trailing="›" disabled={executionBlocked} onClick={() => setConfirm(true)}>결과 보기</Button>
          </span>
        </div>

        {executionStatus}
        <span style={{ font: '400 12px/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
          {draftName && <><strong>{draftName}</strong> · </>}화면 확인용 예시예요. 서버에 저장되지 않아요. 배치 메모는 배치 화면을 벗어나면 사라져요.
        </span>
        {/* 달마다 통장에 남는 돈 — 화면 위쪽 메인 자리 */}
        <div style={{
          flex: '0 0 auto', display: 'flex', flexDirection: 'column', padding: '18px 22px 16px',
          background: 'var(--white)', borderRadius: 18,
          boxShadow: '0 1px 2px rgba(23,21,20,.06), 0 10px 28px rgba(23,21,20,.05)'
        }}>
              <span className="preview-balance-heading" style={{ display: 'flex', alignItems: 'baseline', gap: 10, paddingBottom: 6 }}>
                <span style={{ font: '700 17px/1.3 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>달마다 통장에 남는 돈</span>
                <span style={{ flex: 1, font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                  {keepMode ? '점선은 그 달에 남기려는 돈이에요.' : '마이너스가 되면 빨갛게 표시돼요.'}
                </span>
                <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>단위: 만원</span>
              </span>

              <div className="preview-balance-scroll" role="region" aria-label="월별 예상 잔액 그래프 스크롤" tabIndex={0}><div className="preview-balance-plot">
              <span style={{ position: 'relative', display: 'block', height: H_CH, marginTop: 44 }}>
                {/* 0원 선 */}
                <span aria-hidden="true" style={{
                  position: 'absolute', left: 0, right: 0, top: zeroY, borderTop: '1px solid var(--line-strong)'
                }} />
                <span style={{
                  position: 'absolute', left: 0, top: zeroY + 2, zIndex: 2,
                  font: 'var(--fw-bold) 9px/1 var(--font-num)', color: 'var(--text-muted)'
                }}>0</span>
                <span style={{ position: 'absolute', inset: 0, display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)' }}>
                  {curve.map((v, k) => {
                    const bad = v < TGT[k];
                    const neg = v < 0;
                    const h = Math.max(3, (Math.abs(v) / chSpan) * H_CH);
                    const tgtY = ((chTop - TGT[k]) / chSpan) * H_CH;
                    return (
                      <span key={k} style={{ position: 'relative', height: '100%', padding: '0 4px', boxSizing: 'border-box' }}>
                        {keepMode ? (
                          <span aria-hidden="true" style={{
                            position: 'absolute', left: 1, right: 1, top: tgtY,
                            borderTop: '1px dashed ' + (bad ? '#D92D20' : 'var(--line-strong)')
                          }} />
                        ) : null}
                        <span style={{
                          position: 'absolute', left: 4, right: 4,
                          top: neg ? zeroY : zeroY - h, height: h,
                          borderRadius: neg ? '0 0 8px 8px' : '8px 8px 0 0',
                          background: bad ? '#D92D20' : k === lowM ? 'var(--ink-900)' : '#DFE2E7',
                          transition: 'height .32s cubic-bezier(.2,.8,.2,1), top .32s cubic-bezier(.2,.8,.2,1), background .2s'
                        }} />
                        <span style={{
                          position: 'absolute', left: 0, right: 0, textAlign: 'center', whiteSpace: 'nowrap',
                          top: neg ? zeroY + h + 4 : zeroY - h - 14,
                          font: 'var(--fw-bold) 10px/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                          color: bad ? '#D92D20' : k === lowM ? 'var(--text-title)' : 'var(--text-muted)',
                          transition: 'top .32s cubic-bezier(.2,.8,.2,1)'
                        }}>{v.toLocaleString()}</span>
                        {k === lowM || k === curve.indexOf(Math.max(...curve)) ? (
                          <span aria-hidden="true" style={{
                            position: 'absolute', left: '50%', top: -8, marginLeft: -1,
                            height: Math.max(0, (neg ? zeroY : zeroY - h - 20) + 8),
                            borderLeft: '2px dotted ' + (k === lowM ? '#D92D20' : 'var(--money-in)'),
                            transition: 'height .32s cubic-bezier(.2,.8,.2,1)'
                          }} />
                        ) : null}
                        {k === lowM || k === curve.indexOf(Math.max(...curve)) ? (
                          <span style={{
                            position: 'absolute', left: 0, right: 0, display: 'flex', justifyContent: 'center',
                            top: -34, zIndex: 3
                          }}>
                            <span style={{
                              position: 'relative', padding: '5px 10px', borderRadius: 10, whiteSpace: 'nowrap', boxSizing: 'border-box',
                              background: k === lowM ? '#D92D20' : 'var(--money-in)', color: 'var(--white)',
                              boxShadow: '0 4px 10px rgba(23,21,20,.14)',
                              font: 'var(--fw-bold) 10px/1.3 var(--font-ui)'
                            }}>
                              {k === lowM ? '가장 적은 달' : '가장 많은 달'}
                              <span aria-hidden="true" style={{
                                position: 'absolute', left: '50%', bottom: -4, marginLeft: -4,
                                width: 8, height: 8, borderRadius: 2, transform: 'rotate(45deg)',
                                background: k === lowM ? '#D92D20' : 'var(--money-in)'
                              }} />
                            </span>
                          </span>
                        ) : null}
                      </span>
                    );
                  })}
                </span>
              </span>

              {/* 달 이름 — 그래프 아래 눈금 */}
              <span style={{
                display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)',
                marginTop: 8, paddingTop: 8, borderTop: '1px solid var(--line-soft)'
              }}>
                {curve.map((v, k) => (
                  <span key={k} style={{
                    textAlign: 'center', whiteSpace: 'nowrap',
                    font: 'var(--fw-' + (k === lowM ? 'bold' : 'regular') + ') 11px/1.2 var(--font-num)',
                    color: k === lowM ? 'var(--text-title)' : 'var(--text-muted)'
                  }}>{WHEN_MONTHS[k]}</span>
                ))}
              </span>
              </div></div>
        </div>

        <PreviewBalanceTable months={WHEN_MONTHS} balances={curve} targets={TGT} keepMode={keepMode} />

        <div className="placement-columns" style={{ flex: 1, minHeight: 0, display: 'grid', gridTemplateColumns: '300px minmax(0, 1fr)', gap: 16, alignItems: 'start' }}>

          {/* 왼쪽 기둥 — 스크롤해도 함께 따라오게 */}
          <div style={{
            display: 'flex', flexDirection: 'column', gap: 12, minWidth: 0,
            position: 'sticky', top: 16, alignSelf: 'start'
          }}>

          {/* 고른 카드 */}
          <div style={{
            display: 'flex', flexDirection: 'column', gap: 10, padding: '18px 16px 16px',
            background: 'var(--white)', borderRadius: 16, boxShadow: '0 1px 2px rgba(23,21,20,.06)'
          }}>
            <span style={{ display: 'flex', alignItems: 'baseline', gap: 8, padding: '0 4px' }}>
              <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>고른 카드</span>
              <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-num)', color: 'var(--text-muted)' }}>{CARDS.length}장 · 고정 {lockCount}</span>
            </span>

            {recPick != null && diffCount ? (
              <span style={{
                display: 'flex', alignItems: 'center', gap: 8, padding: '10px 12px', borderRadius: 12,
                background: '#F4F5F7'
              }}>
                <span style={{ flex: 1, font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                  {RECS[recPick].key}안과 {diffCount}곳 달라요. 점선이 추천 위치예요.
                </span>
                <button type="button" onClick={() => applyRec(recPick)} style={{
                  all: 'unset', cursor: 'pointer', whiteSpace: 'nowrap',
                  font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-title)', textDecoration: 'underline'
                }}>되돌리기</button>
              </span>
            ) : null}

            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {shown.map(n => {
                const on = sel === n;
                const lock = !!locks[n];
                const [a] = span[n];
                const runs = runsOf(span, n), reps = runs.length, runLen = prototypeWindow.simRunLen(span, plans, n);
                return (
                  <div className="placement-card" onClick={() => { setSel(n); setRipModal(n); }}  key={n}   style={{
                    all: 'unset', cursor: 'pointer', boxSizing: 'border-box',
                    display: 'flex', alignItems: 'center', gap: 10, padding: '12px 12px', borderRadius: 12,
                    background: on ? '#F4F5F7' : 'transparent',
                    boxShadow: on ? 'inset 0 0 0 1.5px var(--ink-900)' : 'inset 0 0 0 1px var(--line-soft)',
                    transition: 'background .14s, box-shadow .14s'
                  }}>
                    <button type="button" title="눌러서 나비효과 고치기" onClick={() => { setSel(n); setRipModal(n); }} style={{ all: 'unset', cursor: 'pointer',  flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 4 }}>
                      <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{n}</span>
                      <span style={{ font: 'var(--fw-regular) 11px/1.3 var(--font-num)', color: 'var(--text-muted)' }}>
                        {reps > 1 ? runLen + '달씩 ' + reps + '회 · ' + WHEN_MONTHS[a] + ' 시작'
                          : WHEN_MONTHS[a] + '–' + WHEN_MONTHS[runs[0][1]] + ' · ' + runLen + '개월'}
                      </span>
                    </button>
                    <span aria-label={'나비효과 ' + (ripOnOf(n) ? '켜짐' : '꺼짐')} title={'나비효과 ' + (ripOnOf(n) ? '켜짐' : '꺼짐')} style={{
                      flex: '0 0 auto', width: 28, height: 28, borderRadius: 999, boxSizing: 'border-box',
                      display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                      background: ripOnOf(n) ? '#FAE100' : '#F4F5F7',
                      color: ripOnOf(n) ? 'var(--text-title)' : 'var(--ink-300)'
                    }}>{prototypeWindow.lineIcon('butterfly', 15)}</span>
                    <button type="button"  onClick={e => { e.stopPropagation(); toggleLock(n); }}
                      aria-pressed={lock} aria-label={n + (lock ? ' 고정 해제' : ' 고정')} title={lock ? '고정 해제' : '이 카드 고정'} style={{ all: 'unset',
                        cursor: 'pointer', flex: '0 0 auto', width: 28, height: 28, borderRadius: 999,
                        display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                        background: lock ? 'var(--brand)' : '#F4F5F7',
                        color: lock ? 'var(--white)' : 'var(--ink-300)'
                      }}>{prototypeWindow.lineIcon(lock ? 'lock' : 'unlock', 13)}</button>
                  </div>
                );
              })}
            </div>

            {pages > 1 ? (
              <span style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6, paddingTop: 2 }}>
                <button type="button" onClick={() => goPage(pg - 1)} disabled={pg === 0} aria-label="이전 카드" style={{
                  all: 'unset', cursor: pg === 0 ? 'default' : 'pointer', width: 28, height: 28, borderRadius: 999,
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  background: '#F4F5F7', color: pg === 0 ? 'var(--ink-300)' : 'var(--text-body)',
                  font: 'var(--fw-bold) 12px/1 var(--font-ui)'
                }}>‹</button>
                <span style={{ display: 'inline-flex', gap: 5, alignItems: 'center' }}>
                  {Array.from({ length: pages }).map((_, p) => (
                    <button key={p} type="button" onClick={() => goPage(p)} aria-label={p + 1 + '번째 묶음'} style={{
                      all: 'unset', cursor: 'pointer', width: p === pg ? 18 : 7, height: 7, borderRadius: 999,
                      background: p === pg ? 'var(--ink-900)' : 'var(--line)', transition: 'width .18s'
                    }} />
                  ))}
                </span>
                <button type="button" onClick={() => goPage(pg + 1)} disabled={pg === pages - 1} aria-label="다음 카드" style={{
                  all: 'unset', cursor: pg === pages - 1 ? 'default' : 'pointer', width: 28, height: 28, borderRadius: 999,
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  background: '#F4F5F7', color: pg === pages - 1 ? 'var(--ink-300)' : 'var(--text-body)',
                  font: 'var(--fw-bold) 12px/1 var(--font-ui)'
                }}>›</button>
              </span>
            ) : null}

            <span style={{ display: 'flex', alignItems: 'flex-start', gap: 7, padding: '11px 12px', background: '#F4F5F7', borderRadius: 12 }}>
              <span style={{ display: 'inline-flex', flex: '0 0 auto', marginTop: 1, color: 'var(--brand)' }}>{prototypeWindow.lineIcon('lock', 13)}</span>
              <span style={{ font: 'var(--fw-regular) 11px/1.6 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
                고정한 카드는 다시 배치해도 그 자리에 남아요.
              </span>
            </span>
          </div>

          </div>

          {/* 오른쪽 — 타임라인 · 잔액 · 나비효과 */}
          <div style={{ minWidth: 0, display: 'flex', flexDirection: 'column', gap: 16 }}>

          {/* 배치 도우미 — AI 추천 · 되돌리기 · 저장 */}
          <div style={{
            display: 'flex', flexDirection: 'column', gap: 12, padding: '16px 20px 18px',
            background: 'var(--white)', borderRadius: 16, boxShadow: '0 1px 2px rgba(23,21,20,.06)'
          }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
              <span style={{ flex: 1, minWidth: 0, display: 'flex', alignItems: 'baseline', gap: 8, flexWrap: 'wrap' }}>
                <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>AI 추천 배치</span>
                {recFresh ? (
                  <span style={{
                    display: 'inline-flex', alignItems: 'center', gap: 5, whiteSpace: 'nowrap', boxSizing: 'border-box',
                    padding: '4px 9px', borderRadius: 999, background: '#FFFBE0',
                    font: 'var(--fw-bold) 10px/1.3 var(--font-ui)', color: '#6B5B00',
                    animation: 'lfFadeSoft 1.7s ease both'
                  }}>방금 다시 계산했어요</span>
                ) : (
                  <span style={{ font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                    배치를 고치면 바로 다시 계산해요
                  </span>
                )}
              </span>

              <span style={{ display: 'inline-flex', alignItems: 'center', gap: 8, flex: '0 0 auto' }}>
                <button type="button" onClick={undo} disabled={!past.length} title="이전 배치로 되돌리기" style={{
                  all: 'unset', cursor: past.length ? 'pointer' : 'default', whiteSpace: 'nowrap',
                  font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: past.length ? 'var(--text-body)' : 'var(--ink-300)'
                }}>되돌리기</button>
                <span aria-hidden="true" style={{ width: 1, height: 10, background: 'var(--line)' }} />
                <button type="button" onClick={redo} disabled={!future.length} title="되돌린 배치 다시 하기" style={{
                  all: 'unset', cursor: future.length ? 'pointer' : 'default', whiteSpace: 'nowrap',
                  font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: future.length ? 'var(--text-body)' : 'var(--ink-300)'
                }}>다시 실행</button>

                <button type="button" onClick={save} title="현재 화면에서만 쓸 배치 메모를 남겨요"
                  onMouseDown={e => { e.currentTarget.style.transform = 'translateY(3px)'; e.currentTarget.style.boxShadow = '0 1px 0 var(--brand-deep)'; }}
                  onMouseUp={e => { e.currentTarget.style.transform = 'none'; e.currentTarget.style.boxShadow = '0 4px 0 var(--brand-deep), 0 8px 16px rgba(232,68,44,.24)'; }}
                  onMouseLeave={e => { e.currentTarget.style.transform = 'none'; e.currentTarget.style.boxShadow = '0 4px 0 var(--brand-deep), 0 8px 16px rgba(232,68,44,.24)'; }}
                  style={{
                    all: 'unset', cursor: 'pointer', boxSizing: 'border-box', whiteSpace: 'nowrap', marginLeft: 6,
                    display: 'inline-flex', alignItems: 'center', gap: 7, padding: '11px 16px', borderRadius: 12,
                    background: 'var(--brand)', color: 'var(--white)',
                    boxShadow: '0 4px 0 var(--brand-deep), 0 8px 16px rgba(232,68,44,.24)',
                    font: 'var(--fw-bold) 12px/1 var(--font-ui)',
                    transition: 'transform .12s, box-shadow .12s'
                  }}>
                  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9"
                    strokeLinecap="round" strokeLinejoin="round" aria-hidden="true" style={{ flex: '0 0 auto' }}>
                    <path d="M5 4h11l3 3v13H5z" /><path d="M9 4v6h6V4" /><path d="M8 20v-5h8v5" />
                  </svg>
                  지금 배치 저장
                </button>
              </span>
            </span>

            <span style={{ display: 'flex', gap: 10 }}>
              {RECS.map((r, i) => {
                const on = recPick === i;
                return (
                  <button type="button" key={r.key} onClick={() => setRecLoad({ i: i, key: r.key })}
                    onMouseDown={e => { e.currentTarget.style.transform = 'translateY(2px)'; }}
                    onMouseUp={e => { e.currentTarget.style.transform = 'none'; }}
                    onMouseLeave={e => { e.currentTarget.style.transform = 'none'; }}
                    style={{
                      all: 'unset', cursor: 'pointer', boxSizing: 'border-box', flex: 1, minWidth: 0,
                      display: 'flex', alignItems: 'center', gap: 12, padding: '13px 14px', borderRadius: 14,
                      background: on ? 'var(--ink-900)' : 'var(--white)',
                      color: on ? 'var(--white)' : 'var(--text-title)',
                      boxShadow: on ? '0 3px 0 #000, 0 8px 18px rgba(23,21,20,.18)' : 'inset 0 0 0 1px var(--line), 0 2px 0 #EDEAE4',
                      transition: 'transform .12s, box-shadow .16s, background .16s'
                    }}>
                    <span style={{ flex: '0 0 auto', font: 'var(--fw-bold) 13px/1.2 var(--font-ui)', whiteSpace: 'nowrap' }}>{r.key}</span>
                    <span style={{
                      flex: 1, minWidth: 0, font: 'var(--fw-regular) 11px/1.4 var(--font-ui)',
                      color: on ? 'rgba(255,255,255,.7)' : 'var(--text-muted)',
                      overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap'
                    }}>{r.why}</span>
                    <span style={{
                      flex: '0 0 auto', padding: '6px 11px', borderRadius: 9, whiteSpace: 'nowrap', boxSizing: 'border-box',
                      background: on ? 'rgba(255,255,255,.16)' : '#F4F5F7',
                      color: on ? 'var(--white)' : 'var(--text-body)',
                      font: 'var(--fw-bold) 11px/1 var(--font-ui)'
                    }}>{on ? '적용 중' : '적용'}</span>
                  </button>
                );
              })}
            </span>

            {saves.length ? (
              <span style={{
                display: 'flex', alignItems: 'center', gap: 8,
                paddingTop: 10, borderTop: '1px solid var(--line-soft)'
              }}>
                <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-muted)', whiteSpace: 'nowrap', flex: '0 0 auto' }}>배치 메모</span>
                <span style={{ flex: 1, minWidth: 0, display: 'flex', alignItems: 'center', gap: 8, overflowX: 'auto', paddingBottom: 2 }}>
                {saves.map(sv => {
                  const on = vAct === sv.id;
                  return (
                    <span key={sv.id} onMouseEnter={() => setHover(sv.id)} onMouseLeave={() => setHover(null)}
                      style={{ position: 'relative', display: 'inline-flex' }}>
                      <button type="button" onClick={() => restore(sv)}
                        title={'입력 기준 ' + sv.basis + ' · 현재 금액·효과로 배치를 다시 확인해요'} style={{
                          all: 'unset', cursor: 'pointer', boxSizing: 'border-box', whiteSpace: 'nowrap',
                          display: 'inline-flex', alignItems: 'center', padding: '7px 26px 7px 12px', borderRadius: 11,
                          background: on ? 'var(--ink-900)' : 'var(--white)',
                          color: on ? 'var(--white)' : 'var(--text-body)',
                          boxShadow: on ? '0 2px 0 #000' : 'inset 0 0 0 1px var(--line)',
                          font: 'var(--fw-bold) 12px/1 var(--font-ui)'
                        }}>메모 {sv.id}</button>
                      <button type="button" aria-label={'배치 메모 ' + sv.id + ' 삭제'}
                        onClick={() => { dispatchLayout({ type: 'remove', id: sv.id }); setHover(null); }}
                        style={{
                          all: 'unset', cursor: 'pointer', position: 'absolute', top: 6, right: 7,
                          width: 15, height: 15, borderRadius: 999,
                          display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                          background: hover === sv.id ? (vAct === sv.id ? 'rgba(255,255,255,.22)' : '#EDEEF0') : 'transparent',
                          color: vAct === sv.id ? 'var(--white)' : 'var(--text-muted)',
                          font: 'var(--fw-regular) 12px/1 var(--font-ui)'
                        }}>×</button>
                    </span>
                  );
                })}
                </span>
              </span>
            ) : null}
            {layout.error && <span role="alert" style={{ fontSize: 12 }}>{layout.error}</span>}
          </div>

            <div style={{
              display: 'flex', flexDirection: 'column', padding: '18px 20px 20px',
              background: 'var(--white)', borderRadius: 16, boxShadow: '0 1px 2px rgba(23,21,20,.06)',
              opacity: busy ? 0.5 : 1, transition: 'opacity .3s'
            }}>
              <span style={{ display: 'flex', alignItems: 'baseline', gap: 10, paddingBottom: 14 }}>
                <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>1년 배치</span>
                <span id="placement-keyboard-help" style={{ flex: 1, font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                  카드를 끌거나, 첫 회차 카드에서 ← → 키로 시작 달을 옮겨보세요.
                </span>
              </span>

              <span ref={timeline} role="region" aria-label="1년 배치 스크롤" tabIndex={0} style={{ display: 'block', overflowX: 'auto', overflowY: 'hidden', paddingBottom: 2 }}>
              <span style={{ display: 'block', minWidth: 1560 }}>
              <span style={{ display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', paddingBottom: 6 }}>
                {WHEN_MONTHS.map((m, k) => (
                  <span key={m} style={{
                    textAlign: 'center',
                    font: 'var(--fw-' + (k === lowM ? 'bold' : 'regular') + ') 11px/1 var(--font-ui)',
                    color: k === lowM ? 'var(--text-title)' : 'var(--text-muted)'
                  }}>{m}</span>
                ))}
              </span>

              <span style={{
                display: 'flex', flexDirection: 'column', gap: 6, padding: '8px 0 12px',
                maxHeight: openLanes ? 236 : 'none', overflowY: openLanes ? 'auto' : 'visible'
              }}>
                {laneShown.map((lane, li) => {
                  const ripList = lane.filter(n => ripOnOf(n));
                  const laneH = Math.max(62, 36 + ripList.length * 24);
                  return (
                  <span key={li}
                    onDragOver={e => { if (drag) e.preventDefault(); }}
                    onDrop={e => {
                      e.preventDefault();
                      if (!drag) return;
                      const r = e.currentTarget.getBoundingClientRect();
                      const k = Math.max(0, Math.min(11, Math.floor(((e.clientX - r.left) / r.width) * 12)));
                      move(drag, k); setDrag(null);
                    }}
                    style={{ position: 'relative', display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', height: laneH, flex: '0 0 auto' }}>
                    {WHEN_MONTHS.map((m, k) => (
                      <span key={m}
                        onDragOver={e => { if (drag) e.preventDefault(); }}
                        onDrop={e => { e.preventDefault(); if (drag) { move(drag, k); setDrag(null); } }}
                        style={{
                          margin: '0 2px', height: 30, borderRadius: 8,
                          background: drag ? '#EDEFF2' : '#F4F5F7',
                          outline: drag ? '1px dashed var(--line-strong)' : 'none', outlineOffset: -1,
                          transition: 'background .16s'
                        }} />
                    ))}
                    {lane.map(n => {
                      const on = sel === n;
                      const lock = !!locks[n];
                      const SHADES = ['#171514', '#3E4450', '#6B717C', '#A4AAB4'];
                      return runsOf(span, n).map(([a, b], ri) => (
                        <button type="button" data-placement-card={ri === 0 ? n : undefined} aria-label={n + ' 배치 ' + (ri + 1) + '회차 · ' + WHEN_MONTHS[a] + '–' + WHEN_MONTHS[b] + (lock ? ' · 고정' : '')} aria-describedby="placement-keyboard-help" onKeyDown={e => {
                          if (ri !== 0 || (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight')) return;
                          e.preventDefault();
                          keyboardTarget.current = null;
                          if (lock) return;
                          const [from, to] = span[n];
                          const next = Math.max(0, Math.min(11 - (to - from), from + (e.key === 'ArrowRight' ? 1 : -1)));
                          if (next === from) return;
                          keyboardTarget.current = n;
                          setOpenLanes(true);
                          move(n, next);
                        }} key={n + '-' + ri} draggable={!lock && ri === 0}
                          onDragStart={e => { try { e.dataTransfer.setData('text/plain', n); e.dataTransfer.effectAllowed = 'move'; } catch (err) {} setDrag(n); }}
                          onDragEnd={() => setDrag(null)}
                          onDragOver={e => { if (drag) e.preventDefault(); }}
                          onClick={() => { setSel(n); setRipOpen(0); setRipModal(n); }}
                          style={{ all: 'unset',
                            position: 'absolute', top: 0, height: 30, zIndex: on ? 4 : 1,
                            left: 'calc(' + (a / 12) * 100 + '% + 2px)',
                            width: 'calc(' + ((b - a + 1) / 12) * 100 + '% - 4px)',
                            display: 'flex', alignItems: 'center', gap: 6, padding: '0 11px', boxSizing: 'border-box',
                            cursor: lock ? 'default' : ri === 0 ? 'grab' : 'pointer', borderRadius: 8,
                            background: lock ? 'var(--brand)' : SHADES[ri % SHADES.length],
                            boxShadow: on ? '0 0 0 2px var(--white), 0 0 0 4px var(--ink-900)' : '0 1px 3px rgba(23,21,20,.16)',
                            color: !lock && ri % 4 === 3 ? 'var(--ink-900)' : 'var(--white)',
                            opacity: drag === n ? 0.4 : 1,
                            transition: 'left .28s cubic-bezier(.2,.8,.2,1), width .28s cubic-bezier(.2,.8,.2,1), box-shadow .16s'
                          }}>
                          {lock && ri === 0 ? <span style={{ display: 'inline-flex', flex: '0 0 auto' }}>{prototypeWindow.lineIcon('lock', 11)}</span> : null}
                          <span style={{
                            flex: 1, minWidth: 0, font: 'var(--fw-bold) 11px/1.3 var(--font-ui)',
                            whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis'
                          }}>{n}</span>
                        </button>
                      ));
                    })}
                    {/* 나비효과 — 켜진 카드마다 아이콘과 비율만 담은 노란 띠 */}
                    {lane.map(n => {
                      if (!ripOnOf(n)) return null;
                      const cfg = prototypeWindow.ripCfgOf(n, rip);
                      const rs = ['up', 'down']
                        .filter(sd => cfg[sd].pct > 0)
                        .map(sd => prototypeWindow.ripRange(span, plans, n, rip, sd))
                        .filter(Boolean);
                      if (!rs.length) return null;
                      const from = Math.min.apply(null, rs.map(r => r[0]));
                      const to = Math.max.apply(null, rs.map(r => r[1]));
                      const start = runsOf(span, n)[0][0];
                      const legX = ((start + 0.5) / 12) * 100;
                      const row = Math.max(0, ripList.indexOf(n));
                      const boxTop = 36 + row * 24;
                      return (
                        <React.Fragment key={n + '-rip'}>
                          <span aria-hidden="true" style={{
                            position: 'absolute', top: 30, height: boxTop - 30, pointerEvents: 'none',
                            left: 'calc(' + legX + '% - 1px)', borderLeft: '1.5px dashed #C9B400'
                          }} />
                          <span onDragOver={e => { if (drag) e.preventDefault(); }} style={{
                            position: 'absolute', top: boxTop, height: 20, boxSizing: 'border-box',
                            left: 'calc(' + (from / 12) * 100 + '% + 3px)',
                            width: 'calc(' + ((to - from + 1) / 12) * 100 + '% - 6px)',
                            display: 'flex', alignItems: 'center', opacity: n === sel ? 1 : 0.6,
                            transition: 'left .28s cubic-bezier(.2,.8,.2,1), width .28s cubic-bezier(.2,.8,.2,1), opacity .16s'
                          }}>
                          <button type="button"
                            onClick={e => { e.stopPropagation(); setSel(n); setRipModal(n); }}
                            title={n + ' 나비효과 · ' + WHEN_MONTHS[from] + '~' + WHEN_MONTHS[to]} style={{ all: 'unset',
                            cursor: 'pointer', flex: '0 0 auto', height: 20, borderRadius: 6, boxSizing: 'border-box',
                            display: 'inline-flex', alignItems: 'center', gap: 6, padding: '0 8px',
                            background: '#FAE100', border: '1.5px solid #C9B400'
                          }}>
                            <svg width="12" height="12" viewBox="0 0 24 24" aria-hidden="true" style={{ flex: '0 0 auto' }}>
                              <g fill="none" stroke="#4A3E00" strokeWidth="1.7" strokeLinejoin="round" strokeLinecap="round">
                                <path d="M12 8v9" />
                                <path d="M12 9C9.6 4.6 4 3.6 3.2 7.4c-.8 3.8 3.4 5 4.4 5.6-2 .3-4 1.6-3.4 3.6.7 2.2 5.8 1.6 7.8-3.6" />
                                <path d="M12 9c2.4-4.4 8-5.4 8.8-1.6.8 3.8-3.4 5-4.4 5.6 2 .3 4 1.6 3.4 3.6-.7 2.2-5.8 1.6-7.8-3.6" />
                              </g>
                            </svg>
                            <span style={{ display: 'flex', gap: 7, flex: '0 0 auto' }}>
                              {cfg.up.pct > 0 ? (
                                <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-num)', color: '#1A6B47' }}>+{cfg.up.pct}%</span>
                              ) : null}
                              {cfg.down.pct > 0 ? (
                                <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-num)', color: '#9E1C13' }}>−{cfg.down.pct}%</span>
                              ) : null}
                            </span>
                          </button>
                          {/* 적용되는 남은 기간 — 점선 화살표 */}
                          <span aria-hidden="true" style={{ flex: 1, minWidth: 0, height: 0, borderTop: '1.5px dashed #C9B400' }} />
                          <span aria-hidden="true" style={{
                            flex: '0 0 auto', width: 0, height: 0,
                            borderTop: '4px solid transparent', borderBottom: '4px solid transparent',
                            borderLeft: '6px solid #C9B400'
                          }} />
                          </span>
                        </React.Fragment>
                      );
                    })}
                  </span>
                  );
                })}
              </span>

              <span style={{ display: 'flex', alignItems: 'center', gap: 8, padding: '2px 0 8px' }}>
                <span style={{ width: 16, height: 9, borderRadius: 4, background: '#FAE100', border: '1.5px solid #C9B400', boxSizing: 'border-box' }} />
                <span style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>
                  노란 박스는 나비효과가 켜진 카드예요. 점선 화살표는 그 효과가 이어지는 기간이에요. 박스를 누르면 바로 고칠 수 있어요.
                </span>
              </span>

              </span>
              </span>

              {lanes.length > LANE_CAP ? (
                <button type="button" onClick={() => setOpenLanes(v => !v)} style={{
                  all: 'unset', cursor: 'pointer', alignSelf: 'center', padding: '8px 16px', borderRadius: 999,
                  background: '#F4F5F7', font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-body)'
                }}>{openLanes ? '줄 접기' : '카드 ' + hiddenCards + '장 더 보기'}</button>
              ) : null}

            </div>

            {/* 나비효과 — 카드 하나에 박스 하나, 오르는 쪽과 나가는 쪽을 각각 정합니다 */}
            {/* 나비효과 — 배치표에서 카드를 누를면 바로 띄는 모달 */}
            {(() => {
              if (!ripModal || !CARDS.includes(ripModal)) return null;
              const name = ripModal;
              const agg = prototypeWindow.ripAgg(name);
              const cfg = prototypeWindow.ripCfgOf(name, rip);
              const upSum = prototypeWindow.ripSideSum(span, plans, name, rip, 'up');
              const downSum = prototypeWindow.ripSideSum(span, plans, name, rip, 'down');
              const rangeText = side => {
                const r = prototypeWindow.ripRange(span, plans, name, rip, side);
                if (!r) return '—';
                return WHEN_MONTHS[r[0]] + ' ~ ' + WHEN_MONTHS[r[1]];
              };
              const net = upSum + downSum;
              const renderSide = ({ side, sign, col, bg, edge }) => {
                const c = cfg[side];
                const sum = side === 'up' ? upSum : downSum;
                const set = patch => { if (cfg.on) editRip(name, side, patch); };
                const r0 = prototypeWindow.ripRange(span, plans, name, rip, side) || [runsOf(span, name)[0][0], 11];
                const cur = [r0[0], r0[1]];
                const renderMonthPick = ({ val, onPick, min, label }) => (
                  <select aria-label={label} value={val} disabled={!cfg.on} onChange={e => onPick(Number(e.target.value))} style={{
                    flex: 1, minWidth: 0, cursor: cfg.on ? 'pointer' : 'default', appearance: 'none', textAlign: 'center',
                    padding: '10px 8px', borderRadius: 10, border: '1px solid ' + edge, boxSizing: 'border-box',
                    background: 'var(--white)', color: 'var(--text-title)',
                    font: 'var(--fw-bold) 13px/1 var(--font-ui)'
                  }}>
                    {WHEN_MONTHS.map((m, k) => (
                      min != null && k < min ? null : <option key={m} value={k}>{m}</option>
                    ))}
                  </select>
                );
                const renderBump = ({ lab, fn, off }) => (
                  <button type="button" disabled={off || !cfg.on} aria-label={(sign > 0 ? '매출' : '지출') + ' 효과 비율 ' + (lab === '+' ? '늘리기' : '줄이기')} onClick={() => { if (!off && cfg.on) fn(); }} style={{ all: 'unset',
                    cursor: off || !cfg.on ? 'default' : 'pointer', flex: '0 0 auto', width: 32, height: 32, borderRadius: 999,
                    display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                    background: off ? '#F4F5F7' : 'var(--white)',
                    border: '1px solid ' + (off ? 'transparent' : edge),
                    font: 'var(--fw-bold) 16px/1 var(--font-ui)', color: off ? 'var(--ink-300)' : 'var(--text-title)'
                  }}>{lab}</button>
                );
                return (
                  <span style={{
                    flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 16,
                    padding: 20, borderRadius: 18, boxSizing: 'border-box',
                    background: cfg.on ? bg : '#F7F8FA',
                    opacity: cfg.on ? 1 : 0.55, transition: 'opacity .16s, background .16s'
                  }}>
                    <span style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                      <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <span aria-hidden="true" style={{ width: 7, height: 7, borderRadius: 999, background: col, flex: '0 0 auto' }} />
                        <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: col }}>
                          {sign > 0 ? '매출이 늘어요' : '지출이 늘어요'}
                        </span>
                      </span>
                      <span style={{
                        font: '700 30px/1.05 var(--font-num)', fontVariantNumeric: 'tabular-nums', letterSpacing: '-.02em',
                        color: cfg.on ? col : 'var(--ink-300)'
                      }}>{sum > 0 ? '+' : ''}{sum.toLocaleString()}만원</span>
                      <span style={{ font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>
                        1년 합계 · {WHEN_MONTHS[cur[0]]}~{WHEN_MONTHS[cur[1]]}
                      </span>
                    </span>

                    <span style={{ display: 'flex', flexDirection: 'column', gap: 12, paddingTop: 16, borderTop: '1px solid ' + edge }}>
                      <span style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
                        <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}>매출의 몇 %만큼</span>
                        <span style={{
                          display: 'flex', alignItems: 'center', gap: 8, padding: 4, borderRadius: 12,
                          background: 'var(--white)', border: '1px solid ' + edge, boxSizing: 'border-box'
                        }}>
                          {renderBump({ lab: "−", off: c.pct <= 0, fn: () => set({ pct: Math.max(0, c.pct - 1) }) })}
                          <span style={{
                            flex: 1, textAlign: 'center', font: 'var(--fw-bold) 18px/1 var(--font-num)',
                            fontVariantNumeric: 'tabular-nums', color: cfg.on ? col : 'var(--ink-300)'
                          }}>{sign > 0 ? '+' : '−'}{c.pct}%</span>
                          {renderBump({ lab: "+", off: c.pct >= 60, fn: () => set({ pct: Math.min(60, c.pct + 1) }) })}
                        </span>
                      </span>

                      <span style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
                        <span style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
                          <span style={{ flex: 1, font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}>효과가 이어지는 기간</span>
                          <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-body)' }}>{cur[1] - cur[0] + 1}달</span>
                        </span>
                        <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                          {renderMonthPick({ label: (sign > 0 ? '매출' : '지출') + ' 효과 시작 달', val: cur[0], onPick: m => set({ from: m, to: Math.max(m, cur[1]) }) })}
                          <span style={{ flex: '0 0 auto', font: 'var(--fw-regular) 12px/1 var(--font-ui)', color: 'var(--text-muted)' }}>~</span>
                          {renderMonthPick({ label: (sign > 0 ? '매출' : '지출') + ' 효과 종료 달', val: cur[1], onPick: m => set({ from: Math.min(m, cur[0]), to: m }), min: cur[0] })}
                        </span>
                      </span>
                    </span>
                  </span>
                );
              };

              const Wing = ({ size, color }) => (
                <svg width={size} height={size} viewBox="0 0 24 24" aria-hidden="true" style={{ flex: '0 0 auto' }}>
                  <g fill="none" stroke={color} strokeWidth="1.7" strokeLinejoin="round" strokeLinecap="round">
                    <path d="M12 8v9" />
                    <path d="M12 9C9.6 4.6 4 3.6 3.2 7.4c-.8 3.8 3.4 5 4.4 5.6-2 .3-4 1.6-3.4 3.6.7 2.2 5.8 1.6 7.8-3.6" />
                    <path d="M12 9c2.4-4.4 8-5.4 8.8-1.6.8 3.8-3.4 5-4.4 5.6 2 .3 4 1.6 3.4 3.6-.7 2.2-5.8 1.6-7.8-3.6" />
                  </g>
                </svg>
              );

              return (
                <PrototypeDialog label={name + "을 하면 따라오는 일"} onClose={() => setRipModal(null)} style={{
                  position: 'fixed', inset: 0, zIndex: 300, background: 'var(--scrim)',
                  display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 24
                }}>
                <div onClick={e => e.stopPropagation()} style={{
                  width: 'min(720px, 100%)', maxHeight: '88vh', overflowY: 'auto', boxSizing: 'border-box',
                  display: 'flex', flexDirection: 'column', gap: 20, padding: '26px 26px 22px',
                  background: 'var(--white)', borderRadius: 22, boxShadow: '0 20px 56px rgba(23,21,20,.3)'
                }}>
                  {/* 머리 — 무엇을 정하는 화면인지 한 줄로 */}
                  <span className="ripple-heading" style={{ display: 'flex', alignItems: 'flex-start', gap: 12 }}>
                    <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 7 }}>
                      <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                        <Wing size={15} color="#4A3E00" />
                        <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-muted)', letterSpacing: '.02em' }}>나비효과</span>
                        <span style={{
                          padding: '3px 8px', borderRadius: 999, boxSizing: 'border-box',
                          background: cfg.on ? '#FAE100' : '#F4F5F7',
                          border: '1px solid ' + (cfg.on ? '#C9B400' : 'var(--line)'),
                          font: 'var(--fw-bold) 10px/1.3 var(--font-ui)', color: cfg.on ? 'var(--text-title)' : 'var(--text-muted)'
                        }}>{cfg.on ? '적용 중' : '적용 안 함'}</span>
                      </span>
                      <PrototypeDialogTitle style={{ margin: 0,  font: '700 20px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>
                        {name}을 하면 따라오는 일
                      </PrototypeDialogTitle>
                      <span style={{ font: 'var(--fw-regular) 12px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                        따라오는 매출과 지출을 직접 정해서 시뮬레이션에 적용해보세요.
                      </span>
                    </span>
                    {/* 이 카드 고정 — 다시 배치해도 그 자리에 남습니다 */}
                    <button type="button"  aria-label={locks[name] ? '고정 해제' : '이 카드 고정'}
                      title={locks[name] ? '고정 해제' : '이 카드 고정'}
                      onClick={() => toggleLock(name)} style={{ all: 'unset',
                      cursor: 'pointer', flex: '0 0 auto', boxSizing: 'border-box',
                      display: 'inline-flex', alignItems: 'center', gap: 7, height: 34, padding: '0 13px', borderRadius: 999,
                      background: locks[name] ? 'var(--brand)' : '#F4F5F7',
                      color: locks[name] ? 'var(--white)' : 'var(--text-muted)',
                      font: 'var(--fw-bold) 12px/1 var(--font-ui)'
                    }}>
                      <span style={{ display: 'inline-flex', flex: '0 0 auto' }}>{prototypeWindow.lineIcon('lock', 13)}</span>
                      {locks[name] ? '고정됨' : '카드 고정'}
                    </button>
                    <button type="button"  aria-label="닫기" onClick={() => setRipModal(null)} style={{ all: 'unset',
                      cursor: 'pointer', flex: '0 0 auto', width: 34, height: 34, borderRadius: 999,
                      display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                      background: '#F4F5F7', font: 'var(--fw-bold) 16px/1 var(--font-ui)', color: 'var(--text-muted)'
                    }}>×</button>
                  </span>

                  {/* 따라올 수 있는 일 — 이득과 손실을 한 번에 */}
                  <span style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
                    <span style={{ font: 'var(--fw-bold) 13px/1 var(--font-ui)', color: 'var(--text-title)' }}>
                      이 카드를 하면 따라올 수 있는 일
                    </span>
                    <span style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
                      {[].concat(
                        (agg.up.labels || []).map(t => [t, 'up']),
                        (agg.down.labels || []).map(t => [t, 'down'])
                      ).map(([t, sd]) => (
                        <span key={sd + t} style={{
                          display: 'inline-flex', alignItems: 'center', gap: 6, boxSizing: 'border-box',
                          padding: '8px 12px', borderRadius: 10,
                          background: sd === 'up' ? '#EDF7F2' : '#FDF0EE',
                          font: 'var(--fw-regular) 12px/1.3 var(--font-ui)', color: 'var(--text-body)'
                        }}>
                          <span aria-hidden="true" style={{
                            flex: '0 0 auto', font: 'var(--fw-bold) 12px/1 var(--font-num)',
                            color: sd === 'up' ? 'var(--money-in)' : '#D92D20'
                          }}>{sd === 'up' ? '+' : '−'}</span>
                          {t}
                        </span>
                      ))}
                    </span>
                  </span>

                  <span className="ripple-sides" style={{ display: 'flex', gap: 12 }}>
                    {renderSide({ side: "up", sign: 1, col: "var(--money-in)", bg: "#EDF7F2", edge: "rgba(26,107,71,.18)" })}
                    {renderSide({ side: "down", sign: -1, col: "#D92D20", bg: "#FDF0EE", edge: "rgba(217,45,32,.18)" })}
                  </span>

                  {/* 마무리 — 적용할지 말지 한 번에 고릅니다 */}
                  <span className="ripple-actions" style={{ display: 'flex', gap: 10, paddingTop: 4 }}>
                    <button type="button" onClick={() => { editRip(name, 'on', { on: false }); setRipModal(null); }} style={{
                      all: 'unset', cursor: 'pointer', boxSizing: 'border-box', flex: '0 0 auto',
                      padding: '15px 20px', borderRadius: 14, textAlign: 'center',
                      background: '#F4F5F7', color: 'var(--text-body)', font: 'var(--fw-bold) 14px/1 var(--font-ui)'
                    }}>적용 안 하기</button>
                    <button type="button" onClick={() => { editRip(name, 'on', { on: true }); setRipModal(null); }} style={{
                      all: 'unset', cursor: 'pointer', boxSizing: 'border-box', flex: 1,
                      display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8,
                      padding: '15px 20px', borderRadius: 14,
                      background: 'var(--ink-900)', color: 'var(--white)', font: 'var(--fw-bold) 14px/1 var(--font-ui)'
                    }}>
                      <Wing size={16} color="#FAE100" />
                      시뮬레이션에 적용하기
                    </button>
                  </span>

                </div>
                </PrototypeDialog>
              );
            })()}

          </div>
        </div>
      </div>
    );
  };

  prototypeWindow.SimType = function SimType({ onNext, onBack, value, pct: pct0, onDraftChange }) {
    /* 유형은 둘 — 매출의 일부를 지키기 / 1년 매출을 가장 크게 */
    const SALES = prototypeWindow.SALES_M;
    const [sel, setSel] = React.useState(value === '최고 매출형' ? '최고 매출형' : '지키기형');
    const [pct, setPct] = React.useState(pct0 || 30);
    React.useEffect(() => { onDraftChange?.(sel, pct); }, [sel, pct]);
    const avgTgt = Math.round(SALES.reduce((s2, v) => s2 + v, 0) / SALES.length * pct / 100);
    const loTgt = Math.round(Math.min.apply(null, SALES) * pct / 100);
    const hiTgt = Math.round(Math.max.apply(null, SALES) * pct / 100);
    const bump = d => setPct(v => Math.max(10, Math.min(70, v + d)));
    const [why, setWhy] = React.useState(false);

    const TYPES = [
      {
        key: '지키기형',
        rule: '달마다 매출의 일부는 남겨두기',
        body: '달마다 매출이 다르니 남길 금액도 달라져요. 매출이 적은 달에는 ' + loTgt.toLocaleString() +
          '만원, 많은 달에는 ' + hiTgt.toLocaleString() + '만원을 남기게 돼요.',
        fit: '정산이 늦거나 매출이 들쭉날쭉하면 이 유형이 맞아요.',
        note: '다 남기지 못할 수도 있어요. 그때는 가장 가깝게 남기는 배치를 보여드려요.'
      },
      {
        key: '최고 매출형',
        rule: '1년 동안 매출을 가장 많이',
        body: '매출을 늘리는 카드를 먼저 실행해서 1년 매출이 가장 많아지는 순서를 찾아요. 대신 통장에 남는 돈이 적어지는 달이 생길 수 있어요.',
        fit: '여윳돈이 있거나 대출을 받을 수 있을 때 고르세요.',
        note: '통장이 마이너스가 되는 배치는 빼고 보여드려요.'
      }
    ];

    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 22 }}>
        <div className="simulation-heading" style={{ display: 'flex', alignItems: 'flex-end', gap: 16 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6 }}>
            <SimStepBar at={2} />
            <span style={{ font: '700 24px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', paddingTop: 10 }}>
무엇을 먼저 챙길까요?
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
고른 쪽에 맞게 카드 순서를 찾아드려요. 다음 화면에서 언제든 바꿀 수 있어요.
            </span>
          </span>
          <span style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <Button variant="secondary" size="lg" icon="‹" onClick={onBack}>이전</Button>
            <Button variant="primary" size="lg" trailing="›" onClick={() => onNext && onNext(sel, pct)}>카드 배치하러 가기</Button>
          </span>
        </div>

        <div className="simulation-type-columns" style={{ display: 'grid', gridTemplateColumns: 'repeat(2, 1fr)', gap: 16, alignItems: 'stretch' }}>
          {TYPES.map(t => {
            const on = sel === t.key;
            const keep = t.key === '지키기형';
            return (
              <div className="simulation-type-card" onClick={() => setSel(t.key)} key={t.key}  style={{
                all: 'unset', cursor: 'pointer', boxSizing: 'border-box',
                display: 'flex', flexDirection: 'column', gap: 16, padding: '24px 24px 22px',
                border: (on ? 2 : 1) + 'px solid ' + (on ? 'var(--brand)' : 'var(--line)'),
                margin: on ? 0 : 1, transition: 'border-color .18s'
              }}>
                <button type="button" aria-label={t.key} aria-pressed={on} onClick={() => setSel(t.key)} style={{ all: 'unset', cursor: 'pointer',  display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span style={{
                    width: 16, height: 16, flex: '0 0 auto', borderRadius: 8, boxSizing: 'border-box',
                    border: (on ? 5 : 1) + 'px solid ' + (on ? 'var(--brand)' : 'var(--line-strong)')
                  }} />
                  <span style={{ flex: 1, font: '700 19px/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{t.key}</span>
                  <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-body)' }}>{t.rule}</span>
                </button>

                {keep ? (
                  <span style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: '18px 18px 16px', background: 'var(--ivory-100)' }}>
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                      달마다 매출에서 남겨둘 비율
                    </span>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
                      {[['−', -5], ['+', 5]].map(([lab, d], di) => (
                        <React.Fragment key={lab}>
                          {di === 1 ? (
                            <span style={{ display: 'flex', alignItems: 'baseline', gap: 3, minWidth: 88, justifyContent: 'center' }}>
                              <span style={{
                                font: '700 34px/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                                color: on ? 'var(--brand)' : 'var(--text-title)'
                              }}>{pct}</span>
                              <span style={{ font: 'var(--fw-bold) 17px/1 var(--font-ui)', color: on ? 'var(--brand)' : 'var(--text-title)' }}>%</span>
                            </span>
                          ) : null}
                          <button type="button" aria-label={d < 0 ? '남겨둘 비율 줄이기' : '남겨둘 비율 늘리기'} disabled={d < 0 ? pct <= 10 : pct >= 70}
                            onClick={e => { e.stopPropagation(); setSel('지키기형'); bump(d); }}
                            style={{ all: 'unset',
                              cursor: 'pointer', boxSizing: 'border-box', width: 40, height: 40,
                              display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                              border: '1px solid var(--line-strong)', background: 'var(--white)',
                              font: 'var(--fw-bold) 18px/1 var(--font-ui)',
                              color: (d < 0 ? pct <= 10 : pct >= 70) ? 'var(--ink-300)' : 'var(--text-title)'
                            }}>{lab}</button>
                        </React.Fragment>
                      ))}
                      <span style={{ flex: 1, display: 'flex', alignItems: 'flex-start', justifyContent: 'flex-end', gap: 7 }}>
                        <span style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 3 }}>
                          <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', color: 'var(--text-title)' }}>
                            평균 {avgTgt.toLocaleString()}만원
                          </span>
                          <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                            달마다 남길 돈
                          </span>
                        </span>
                        <button type="button"  aria-label="이 금액은 어떻게 나왔나요?" title="이 금액은 어떻게 나왔나요?"
                          onClick={e => { e.stopPropagation(); setWhy(true); }}
                          style={{ all: 'unset',
                            cursor: 'pointer', boxSizing: 'border-box', flex: '0 0 auto',
                            width: 18, height: 18, borderRadius: 9,
                            display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                            border: '1px solid var(--line-strong)', background: 'var(--white)',
                            font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-muted)'
                          }}>?</button>
                      </span>
                    </span>
                    {/* 막대 하나가 그 달 예상 매출 — 아래 칠한 부분이 지킬 몫입니다 */}
                    <span style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
                      <span style={{ display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', gap: 3, height: 58, alignItems: 'flex-end' }}>
                        {SALES.map((v, k) => {
                          const full = (v / Math.max.apply(null, SALES)) * 58;
                          return (
                            <span key={k} style={{ position: 'relative', height: full, background: 'var(--ink-200)' }}>
                              <span style={{
                                position: 'absolute', left: 0, right: 0, bottom: 0, height: (pct / 100) * full,
                                background: on ? 'var(--brand)' : 'var(--ink-300)', transition: 'height .2s'
                              }} />
                            </span>
                          );
                        })}
                      </span>
                      <span style={{ display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', gap: 3 }}>
                        {prototypeWindow.SIM_MONTHS.map(m => (
                          <span key={m} style={{ textAlign: 'center', font: 'var(--fw-regular) 8px/1 var(--font-num)', color: 'var(--text-muted)' }}>
                            {m.replace('월', '')}
                          </span>
                        ))}
                      </span>
                      <span style={{ display: 'flex', alignItems: 'center', gap: 12, paddingTop: 2 }}>
                        {[['그 달 예상 매출', 'var(--ink-200)'], ['남겨둘 돈', on ? 'var(--brand)' : 'var(--ink-300)']].map(([lab, bg]) => (
                          <span key={lab} style={{ display: 'inline-flex', alignItems: 'center', gap: 5 }}>
                            <span style={{ width: 9, height: 9, background: bg, flex: '0 0 auto' }} />
                            <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{lab}</span>
                          </span>
                        ))}
                      </span>
                    </span>
                  </span>
                ) : (
                  <span style={{ display: 'flex', flexDirection: 'column', gap: 10, padding: '18px 18px 16px', background: 'var(--ivory-100)' }}>
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                      이 유형이 노리는 것
                    </span>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 14, minHeight: 40 }}>
                      <span style={{
                        font: '700 34px/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                        color: on ? 'var(--brand)' : 'var(--text-title)'
                      }}>매출</span>
                      <span style={{ flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 3 }}>
                        <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)', color: 'var(--text-title)' }}>1년 매출 가장 많이</span>
                        <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>남길 돈은 정하지 않아요</span>
                      </span>
                    </span>
                    <span style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
                      <span style={{ display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', gap: 3, height: 58, alignItems: 'flex-end' }}>
                        {SALES.map((v, k) => {
                          const base = (v / Math.max.apply(null, SALES)) * 44;
                          return (
                            <span key={k} style={{ display: 'flex', flexDirection: 'column', justifyContent: 'flex-end' }}>
                              <span style={{ height: (k / 11) * 14, background: on ? 'var(--brand)' : 'var(--ink-300)' }} />
                              <span style={{ height: base, background: 'var(--ink-200)' }} />
                            </span>
                          );
                        })}
                      </span>
                      <span style={{ display: 'grid', gridTemplateColumns: 'repeat(12, 1fr)', gap: 3 }}>
                        {prototypeWindow.SIM_MONTHS.map(m => (
                          <span key={m} style={{ textAlign: 'center', font: 'var(--fw-regular) 8px/1 var(--font-num)', color: 'var(--text-muted)' }}>
                            {m.replace('월', '')}
                          </span>
                        ))}
                      </span>
                      <span style={{ display: 'flex', alignItems: 'center', gap: 12, paddingTop: 2 }}>
                        {[['그 달 예상 매출', 'var(--ink-200)'], ['카드로 늘어나는 매출', on ? 'var(--brand)' : 'var(--ink-300)']].map(([lab, bg]) => (
                          <span key={lab} style={{ display: 'inline-flex', alignItems: 'center', gap: 5 }}>
                            <span style={{ width: 9, height: 9, background: bg, flex: '0 0 auto' }} />
                            <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{lab}</span>
                          </span>
                        ))}
                      </span>
                    </span>
                  </span>
                )}

                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty', minHeight: 44 }}>{t.body}</span>

                <span style={{ display: 'flex', alignItems: 'flex-start', gap: 7, paddingTop: 12, marginTop: 'auto', borderTop: '1px solid var(--line)' }}>
                  <span style={{
                    width: 5, height: 5, marginTop: 6, borderRadius: 3, flex: '0 0 auto',
                    background: on ? 'var(--brand)' : 'var(--ink-300)'
                  }} />
                  <span style={{ font: 'var(--fw-regular) 11px/1.6 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
                    {t.fit} {t.note}
                  </span>
                </span>
              </div>
            );
          })}
        </div>

        {why ? (
          <PrototypeDialog label="이 금액은 어떻게 나왔나요?" onClose={() => setWhy(false)} style={{
            position: 'fixed', inset: 0, zIndex: 400, background: 'rgba(23,21,20,.42)',
            display: 'flex', alignItems: 'center', justifyContent: 'center', padding: 24
          }}>
            <span onClick={e => e.stopPropagation()} style={{
              width: 420, maxWidth: '100%', boxSizing: 'border-box',
              display: 'flex', flexDirection: 'column', gap: 14, padding: '24px 24px 20px',
              background: 'var(--white)', border: '1px solid var(--line-strong)'
            }}>
              <span style={{ display: 'flex', alignItems: 'flex-start', gap: 12 }}>
                <PrototypeDialogTitle style={{ margin: 0,  flex: 1, font: '700 17px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>
이 금액은 어떻게 나왔나요?
                </PrototypeDialogTitle>
                <button type="button" aria-label="닫기" onClick={() => setWhy(false)} style={{ all: 'unset',
                  cursor: 'pointer', font: 'var(--fw-regular) 16px/1 var(--font-ui)', color: 'var(--text-muted)'
                }}>×</button>
              </span>
              <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-body)', textWrap: 'pretty' }}>
지난 1년 매출을 보고 앞으로 1년 매출을 예상했어요. 그 예상 매출의 {pct}%가 그 달에 남겨둘 돈이에요.
              </span>
              <span style={{ display: 'flex', flexDirection: 'column', gap: 8, padding: '14px 16px', background: 'var(--ivory-100)' }}>
                {[['예상 매출 평균', Math.round(SALES.reduce((s2, v) => s2 + v, 0) / SALES.length).toLocaleString() + '만원'],
                  ['남겨둘 비율', pct + '%'],
                  ['달마다 남길 돈', loTgt.toLocaleString() + ' ~ ' + hiTgt.toLocaleString() + '만원']].map(([k, v]) => (
                  <span key={k} style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
                    <span style={{ flex: 1, font: 'var(--fw-regular) var(--fs-xs)/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                    <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', fontVariantNumeric: 'tabular-nums', color: 'var(--text-title)' }}>{v}</span>
                  </span>
                ))}
              </span>
              <span style={{ font: 'var(--fw-regular) 11px/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
예상이라 실제와 다를 수 있어요. 매출이 들어오는 대로 다시 계산해요.
              </span>
            </span>
          </PrototypeDialog>
        ) : null}
      </div>
    );
  };

  prototypeWindow.AiCompose = function AiCompose({ onNext }) {
    const d = prototypeWindow.LF_DATA;
    const [text, setText] = React.useState(d.aiRequest);
    const [picked, setPicked] = React.useState({});
    const parse = a => {
      const m = String(a).match(/-?[\d,]+/);
      return m ? { pre: a.slice(0, m.index), n: Number(m[0].replace(/,/g, '')), post: a.slice(m.index + m[0].length) } : null;
    };
    const stepOf = n => (Math.abs(n) >= 500 ? 100 : Math.abs(n) >= 100 ? 50 : Math.abs(n) >= 10 ? 5 : 1);
    const togglePick = c => setPicked(p => {
      const next = { ...p };
      if (next[c.label]) delete next[c.label];
      else next[c.label] = parse(c.amount) ? parse(c.amount).n : null;
      return next;
    });
    const bump = (c, dir) => setPicked(p => {
      const cur = p[c.label];
      if (cur == null) return p;
      return { ...p, [c.label]: cur + dir * stepOf(cur) };
    });
    const pickCount = Object.keys(picked).length;
    return (
      <>
        <Panel style={{ flex: 1, minWidth: 0 }}>
          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 16, padding: '0 48px 48px' }}>
            <h1 style={{ margin: 0, font: 'var(--fw-bold) var(--fs-display)/1.25 var(--font-ui)', color: 'var(--text-title)', textAlign: 'center', whiteSpace: 'nowrap' }}>
              하고 싶은 계획을 말로 알려주세요
            </h1>
            <p style={{ margin: 0, font: 'var(--fw-regular) var(--fs-body)/1.7 var(--font-ui)', color: 'var(--text-muted)', textAlign: 'center' }}>
              숫자를 직접 입력하지 않아도 돼요. AI 도우미가 카드와 조건으로 정리해드릴게요.
            </p>
            <></>
            <div style={{
              width: '100%', maxWidth: 720, background: 'var(--white)', border: '2px solid var(--purple-200)',
              borderRadius: 'var(--radius-lg)', boxShadow: 'var(--shadow-card)', padding: 14,
              display: 'flex', flexDirection: 'column', gap: 10
            }}>
              <textarea value={text} onChange={e => setText(e.target.value)} rows={3} style={{
                all: 'unset', width: '100%', resize: 'none',
                font: 'var(--fw-bold) var(--fs-h3)/1.6 var(--font-ui)', color: 'var(--text-title)'
              }} />
            </div>
            <div style={{ width: '100%', maxWidth: 720, display: 'flex', flexDirection: 'column', gap: 8 }}>
              <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-body)' }}>이렇게 말해보세요</span>
              {d.aiExamples.map(ex => (
                <button type="button" key={ex} onClick={() => setText(ex)} style={{
                  all: 'unset', cursor: 'pointer', padding: '10px 12px', borderRadius: 'var(--radius-md)',
                  background: 'var(--white)', border: '1px solid var(--line)',
                  font: 'var(--fw-regular) var(--fs-sm)/1.5 var(--font-ui)', color: 'var(--text-body)'
                }}>“{ex}”</button>
              ))}
            </div>
            <div style={{
              width: '100%', maxWidth: 720, marginTop: 6, paddingTop: 18, borderTop: '1px solid var(--line-soft)',
              display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8
            }}>
              <Button variant="primary" size="lg" trailing="›" icon="✨" onClick={onNext} style={{ minWidth: 320 }}>시나리오 생성하기</Button>
              <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                {pickCount ? '적어주신 계획과 고른 카드 ' + pickCount + '장으로 만들어요.' : '적어주신 계획으로 카드를 정리해 시나리오를 만들어요.'}
              </span>
            </div>
          </div>
        </Panel>
        <Panel icon={<span>🗂</span>} title="카드로 직접 만들기" subtitle="자주 쓰는 카드예요. 눌러서 담으면 돼요."
          style={{ width: 330, flex: '0 0 auto' }}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {d.cardLibrary.map(c => {
                const on = Object.prototype.hasOwnProperty.call(picked, c.label);
                const p = parse(c.amount);
                const val = picked[c.label];
                return (
                  <div key={c.label} style={{
                    display: 'flex', alignItems: 'center', gap: 8, padding: '8px 10px',
                    borderRadius: 'var(--radius-md)', background: on ? 'var(--purple-50)' : 'var(--white)',
                    border: (on ? 2 : 1) + 'px solid ' + (on ? 'var(--purple-600)' : 'var(--line)')
                  }}>
                    <button type="button" onClick={() => togglePick(c)} style={{
                      all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8, flex: 1, minWidth: 0
                    }}>
                      <span style={{
                        width: 20, height: 20, flex: '0 0 auto', borderRadius: 6, display: 'flex', alignItems: 'center', justifyContent: 'center',
                        background: on ? 'var(--purple-600)' : 'var(--white)',
                        border: '1px solid ' + (on ? 'var(--purple-600)' : 'var(--line)'),
                        font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: 'var(--white)'
                      }}>{on ? '✓' : ''}</span>
                      {prototypeWindow.pxIcon(c.icon)}
                      <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: on ? 'var(--purple-800)' : 'var(--text-body)' }}>{c.label}</span>
                    </button>
                    {on && p ? (
                      <span style={{ display: 'flex', alignItems: 'center', gap: 4, flex: '0 0 auto' }}>
                        <button type="button" onClick={() => bump(c, -1)} style={{
                          all: 'unset', cursor: 'pointer', width: 24, height: 24, borderRadius: 'var(--radius-pill)',
                          background: 'var(--white)', border: '1px solid var(--line)', textAlign: 'center',
                          font: 'var(--fw-bold) var(--fs-sm)/22px var(--font-ui)', color: 'var(--text-body)'
                        }}>−</button>
                        <span style={{ minWidth: 74, textAlign: 'right', font: 'var(--fw-bold) var(--fs-sm)/1.2 var(--font-num)', color: 'var(--text-title)', whiteSpace: 'nowrap' }}>
                          {p.pre}{val.toLocaleString()}{p.post}
                        </span>
                        <button type="button" onClick={() => bump(c, 1)} style={{
                          all: 'unset', cursor: 'pointer', width: 24, height: 24, borderRadius: 'var(--radius-pill)',
                          background: 'var(--white)', border: '1px solid var(--line)', textAlign: 'center',
                          font: 'var(--fw-bold) var(--fs-sm)/22px var(--font-ui)', color: 'var(--text-body)'
                        }}>+</button>
                      </span>
                    ) : (
                      <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1.2 var(--font-num)', color: 'var(--text-muted)', whiteSpace: 'nowrap' }}>{c.amount}</span>
                    )}
                  </div>
                );
              })}
            </div>
          </div>
        </Panel>
      </>
    );
  };

  /* ── 7. AI 되묻기 (필수값 누락) ─────────────────────────────── */
  prototypeWindow.AiAsk = function AiAsk({ onAnswer, onBack }) {
    const q = prototypeWindow.LF_DATA.aiAsk;
    const [pick, setPick] = React.useState(null);
    return (
      <div style={{ minWidth: 0 }}>
        <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 16, padding: '48px 48px 0' }}>
          <div style={{ display: 'flex', alignItems: 'flex-start', gap: 14 }}>
            <></>
            <div style={{
              background: 'var(--white)', border: '1px solid var(--line)', borderRadius: 'var(--radius-lg)',
              boxShadow: 'var(--shadow-card)', padding: '16px 20px', maxWidth: 520
            }}>
              <div style={{ font: 'var(--fw-bold) var(--fs-h2)/1.5 var(--font-ui)', color: 'var(--text-title)' }}>{q.question}</div>
              <div style={{ marginTop: 6, font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                {q.hint}. 정확하지 않아도 괜찮아요. 나중에 바꿀 수 있어요.
              </div>
            </div>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <Badge tone="decision">{q.card}</Badge>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1 var(--font-ui)', color: 'var(--text-muted)' }}>의</span>
            <Badge tone="warn">{q.field} 값이 없어요</Badge>
          </div>
          <div style={{ display: 'flex', gap: 10 }}>
            {q.options.map(o => (
              <button type="button" key={o} onClick={() => setPick(o)} style={{
                all: 'unset', cursor: 'pointer', padding: '14px 26px', borderRadius: 'var(--radius-md)',
                background: pick === o ? 'var(--blue-50)' : 'var(--white)',
                border: `${pick === o ? 2 : 1}px solid ${pick === o ? 'var(--blue-500)' : 'var(--line)'}`,
                font: 'var(--fw-bold) var(--fs-h3)/1 var(--font-num)', whiteSpace: 'nowrap',
                color: pick === o ? 'var(--blue-600)' : 'var(--text-title)'
              }}>{o}</button>
            ))}
          </div>
          <div style={{ width: 340 }}>
            <Input size="sm" placeholder="예) 265만원" hint="직접 입력할 수도 있어요" />
          </div>
          <div style={{ display: 'flex', gap: 8 }}>
            <Button variant="ghost" icon="←" onClick={onBack}>계획 다시 쓰기</Button>
            <Button variant="primary" size="lg" trailing="›" onClick={onAnswer}>이 값으로 계속하기</Button>
          </div>
          <TipBox label="TIP" style={{ maxWidth: 560 }}>필수값이 없으면 AI가 숫자를 만들어내지 않고 사장님께 물어봐요.</TipBox>
        </div>
      </div>
    );
  };

  /* ── 8. AI가 만든 카드 확인 ────────────────────────────────── */
  prototypeWindow.AiCards = function AiCards({ onRun, onBack }) {
    const d = prototypeWindow.LF_DATA;
    const CONDS = ['머신은 올해 안에 구매', '직원 채용은 미루지 않기', '새 대출은 받지 않기', '머신 값은 나눠 내도 됨', '광고 시점은 옮겨도 됨'];
    const [keep, setKeep] = React.useState([CONDS[0], CONDS[1]]);
    const toggleCond = k => setKeep(v => (v.includes(k) ? v.filter(x => x !== k) : [...v, k]));
    return (
      <>
        <Panel style={{ flex: 1, minWidth: 0 }}>
          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 22, padding: '48px 48px 0' }}>
            <h1 style={{ margin: 0, font: 'var(--fw-bold) var(--fs-display)/1.2 var(--font-ui)', color: 'var(--text-title)', whiteSpace: 'nowrap' }}>최종 선택 카드</h1>
            <div style={{ width: '100%', maxWidth: 560 }}>
              <prototypeWindow.SectionLabel count={Object.values(d.cards).length}>선택한 카드</prototypeWindow.SectionLabel>
              <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
                {Object.values(d.cards).map(c => (
                  <GameCard key={c.id} variant="chip" category={c.category} label={c.label} amount={c.amount} icon={prototypeWindow.pxIcon(c.icon)} />
                ))}
              </div>
            </div>
            <div style={{ display: 'flex', gap: 14, marginTop: 4 }}>
              <Button variant="secondary" size="lg" onClick={onBack} style={{ minWidth: 200 }}>카드 다시 선택하기</Button>
              <Button variant="primary" size="lg" onClick={onRun} style={{ minWidth: 200 }}>미래 실험하기</Button>
            </div>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
              선택한 카드로 여러 미래를 실험해 가장 안전한 조합을 찾아드려요.
            </span>
          </div>
        </Panel>
        <Panel icon={<span>🧮</span>} title="실행 요약" style={{ width: 300, flex: '0 0 auto' }}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
            {[['만들 카드', '2장'], ['탐색할 조합', '18가지'], ['시뮬레이션 기간', '1년 (9월 ~ 다음 8월)'], ['기준 데이터', '내 가게 사본 · 오늘 14:03 · 14:03']].map(([k, v]) => (
              <div key={k} style={{ display: 'flex', flexDirection: 'column', gap: 2, paddingBottom: 10, borderBottom: '1px solid var(--line-soft)' }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{v}</span>
              </div>
            ))}
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
              <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.4 var(--font-ui)', color: 'var(--text-title)' }}>
                꼭 지킬 조건을 골라주세요
              </span>
              <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                고른 조건은 그대로 두고, 나머지만 바꿔가며 여러 미래를 만들어요.
              </span>
              {CONDS.map(c => {
                const on = keep.includes(c);
                return (
                  <button type="button" key={c} onClick={() => toggleCond(c)} style={{
                    all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8,
                    padding: '10px 11px', borderRadius: 'var(--radius-md)',
                    background: on ? 'var(--purple-50)' : 'var(--white)',
                    border: (on ? 2 : 1) + 'px solid ' + (on ? 'var(--purple-600)' : 'var(--line)')
                  }}>
                    <span style={{ fontSize: 13 }}>{on ? '🔒' : '🔍'}</span>
                    <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-sm)/1.4 var(--font-ui)', color: on ? 'var(--purple-800)' : 'var(--text-body)' }}>{c}</span>
                    <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: on ? 'var(--purple-600)' : 'var(--text-muted)' }}>
                      {on ? '꼭 지킴' : '바꿔도 됨'}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>
        </Panel>
      </>
    );
  };

  function ConditionBox({ tone, icon, title, items, note }) {
    return (
      <div style={{
        background: `var(--${tone}-bg)`, border: `1px solid var(--${tone}-line)`,
        borderRadius: 'var(--radius-md)', padding: '12px 13px', display: 'flex', flexDirection: 'column', gap: 8
      }}>
        <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.2 var(--font-ui)', color: `var(--${tone}-text)` }}>{icon} {title}</span>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
          {items.map(i => (
            <span key={i} style={{
              background: 'var(--white)', border: '1px solid var(--line-soft)', borderRadius: 'var(--radius-sm)',
              padding: '7px 9px', font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-body)'
            }}>{i}</span>
          ))}
        </div>
        <span style={{ font: 'var(--fw-regular) 10px/1.5 var(--font-ui)', color: `var(--${tone}-text)`, opacity: .8 }}>{note}</span>
      </div>
    );
  }

  /* ── 9. 여러 미래 비교 ─────────────────────────────────────── */
  prototypeWindow.CandidateCompare = function CandidateCompare({ onPick, onBack }) {
    const d = prototypeWindow.LF_DATA;
    const [sel, setSel] = React.useState('균형형');
    const cur = d.candidates.find(c => c.key === sel);
    const tone = { best: 'success', ok: 'info', fail: 'danger' };
    return (
      <>
        <Panel style={{ flex: 1, minWidth: 0 }} icon={<span>🔮</span>}
          title="18가지 미래를 살아봤어요" subtitle="사장님 조건을 지키면서, 세 가지 유형으로 정리해 추천해드려요."
          actions={<Button variant="ghost" size="sm" icon="←" onClick={onBack}>조건 수정</Button>}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div style={{
              padding: '13px 15px', borderRadius: 'var(--radius-md)', background: 'var(--decision-bg)',
              border: '1px solid var(--decision-line)'
            }}>
              <span style={{ font: 'var(--fw-bold) var(--fs-h3)/1.6 var(--font-ui)', color: 'var(--decision-text)' }}>
                직원을 10월에 채용하고 머신을 12월에 6개월 분할로 사면, 새 대출 없이 두 계획을 모두 할 수 있어요.
              </span>
              <div style={{ marginTop: 4, font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-body)' }}>
                이때 1년 중 가장 낮은 잔액은 +142만원이에요.
              </div>
            </div>

            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 12 }}>
              {d.candidates.map(c => {
                const active = c.key === sel;
                return (
                  <div key={c.key} onClick={() => setSel(c.key)} style={{
                    cursor: 'pointer', padding: '13px 14px', borderRadius: 'var(--radius-md)',
                    background: active ? 'var(--blue-50)' : 'var(--white)',
                    border: `${active ? 2 : 1}px solid ${active ? 'var(--blue-500)' : 'var(--line)'}`,
                    boxShadow: 'var(--shadow-card)', display: 'flex', flexDirection: 'column', gap: 9
                  }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                      <span style={{
                        width: 26, height: 26, borderRadius: 'var(--radius-pill)', flex: '0 0 auto', display: 'flex', alignItems: 'center', justifyContent: 'center',
                        background: c.state === 'fail' ? 'var(--danger-bg)' : c.state === 'best' ? 'var(--decision-dot)' : 'var(--ivory-100)',
                        border: '1px solid ' + (c.state === 'fail' ? 'var(--danger-line)' : c.state === 'best' ? 'var(--decision-dot)' : 'var(--line)'),
                        fontSize: 13
                      }}>{c.mark}</span>
                      <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-h4)/1.2 var(--font-ui)', color: 'var(--text-title)' }}>{c.key}</span>
                      <Badge tone={tone[c.state]} size="sm">{c.state === 'best' ? '추천' : c.state === 'fail' ? '불가' : '가능'}</Badge>
                    </div>
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>{c.label}</span>
                    <div style={{ display: 'flex', flexDirection: 'column', gap: 4, borderTop: '1px solid var(--line-soft)', paddingTop: 8 }}>
                      {[['부족한 돈', c.gap, c.state === 'fail'], ['가장 적은 잔액', c.low, c.state === 'fail'], ['일정 지연', c.delay, false], ['금융비용', c.cost, false]].map(([k, v, bad]) => (
                        <div key={k} style={{ display: 'flex', justifyContent: 'space-between', gap: 6 }}>
                          <span style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                          <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1.3 var(--font-num)', whiteSpace: 'nowrap', color: bad ? 'var(--money-out)' : 'var(--text-title)' }}>{v}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                );
              })}
            </div>

            <Panel title={sel + ' · ' + cur.label} subtitle={cur.note} style={{ boxShadow: 'none' }}>
              <LineChart height={190} unit="원" labels={d.months}
                series={[{ name: '지금 그대로', color: 'var(--blue-500)', values: d.baseline },
                         { name: sel, color: cur.state === 'fail' ? 'var(--sudden-text)' : 'var(--decision-dot)',
                           values: d.plan.map(v => (cur.state === 'fail' ? v - 1400000 : cur.key === '안정형' ? v + 380000 : v)) }]} />
            </Panel>
          </div>
        </Panel>
        <Panel icon={<span>⚖</span>} title={sel + ' · 무엇을 얻고 무엇을 포기했나'} subtitle="선택한 유형이 다른 유형보다 무엇을 얻고 잃는지 보여드려요."
          style={{ width: 344, flex: '0 0 auto' }}>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {(d.tradeoffs[sel] || []).map((i, k) => <InsightItem key={k} tone={i.tone} icon={i.icon}>{i.text}</InsightItem>)}
            <div style={{ borderTop: '1px solid var(--line-soft)', paddingTop: 10, display: 'flex', flexDirection: 'column', gap: 8 }}>
              <Button variant="primary" size="lg" trailing="›" full onClick={() => onPick(sel)}>{sel}으로 편집하기</Button>
              <Button variant="secondary" full>다른 조건으로 다시 탐색</Button>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
              편집하기를 누르면 이 유형의 배치가 시나리오 편집기로 넘어가요. 거기서 카드를 옮기며 결과를 바로 확인할 수 있어요.
            </span>
            </div>
            <TipBox tone="info">겨울 매출 -15% 같은 스트레스를 더하면 결과가 달라져요. 결과 화면에서 넣어볼 수 있어요.</TipBox>
          </div>
        </Panel>
      </>
    );
  };
})();

