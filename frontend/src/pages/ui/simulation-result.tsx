// @ts-nocheck -- mechanically preserved v7 screen behavior; typed at the app boundary.
/* eslint-disable */
import React from 'react'
import { A, DS, prototypeWindow } from '@/shared/lib/prototype-runtime'
const LFASSET = A;
(function () {
  const { Panel, Button, Badge, StatCard, InsightItem, LineChart, DataTable, GameCard, Tabs, IconButton } = prototypeWindow.DS;

  /* ── 시뮬레이션 결과 · 분석 리포트 ─────────────────────── */
  /* ── 시뮬레이션 결과 · 분석 리포트 ─────────────────────── */
  /* ── 시뮬레이션 결과 · 분석 리포트 ─────────────────────── */
  /* 카드 배치 화면과 같은 계산식을 씁니다 */
  prototypeWindow.SIM_MONTHS = ['9월', '10월', '11월', '12월', '1월', '2월', '3월', '4월', '5월', '6월', '7월', '8월'];
  /* 지난 1년 달마다 들어온 돈 (만원) — 진단 차트와 챗봇이 같이 씁니다 */
  prototypeWindow.SALES_M = [1180, 1240, 1390, 1520, 1090, 1010, 1150, 1240, 1310, 1420, 1380, 1530];
  /* 소상공인365에서 받아오는 우리 동네 값 — 챗봇 답이 모두 이 값을 씁니다 */
  prototypeWindow.MARKET = {
    cafes: 84, avgSales: 1140, myAvg: 1288, survive3: 62, close3: 38,
    open1y: 12, close1y: 9, deliveryAvg: 23, myDelivery: 20
  };
  const SIM_BASE = [1000, 1080, 1110, 1150, 1120, 1220, 1140, 1230, 930, 1010, 1090, 1160];
  const SIM_PAST = [820, 880, 930, 970, 890, 910, 950, 1000, 1030, 1060, 980, 1000];
  /* 결정 카드가 한 달에 움직이는 돈 (만원) — 배치·결과·저장 화면이 함께 씁니다 */
  prototypeWindow.SIM_MONEY = { '직원 채용': -280, '알바 채용': -120, '급여 인상 · 보너스': -60, '근무시간 변경': -40, '외주 활용': -30,
    '커피머신 구매': -500, '장비 렌탈': -35, '인테리어 공사': -800, '매장 확장 · 이전': -2000, '리모델링 · 유지보수': -300,
    '광고비 집행': -100, '배달앱 입점': 180, '신메뉴 출시': -80, '가격 인상': 76, '멤버십 · 쿠폰': -20,
    '대출 상환': -300, '추가 대출': 1000, '임대료 재계약': -20, '보험 · 세금 정리': -12,
    '원재료 거래처 변경': -45, '대량 선구매': -400, '재고 관리 개선': -50,
    '원재료비 상승': -70, '정산 지연': 0, '매출 급감': -230, '돌발 지출': -100 };
  /* 카드마다 따라오는 일 — 켜둔 항목만 계산에 들어갑니다.
     m: 만원/월, when: 'during'(하는 동안) | 'after'(끝난 다음 달부터) */
  /* 카드마다 따라오는 일 — 그 달 매출의 몇 %가 몇 달 동안 오가는지로 잡습니다.
     [이름, 방향(+1 수입 / -1 지출), 비율(%), 기간(달), 시작(start=하는 달부터 / after=끝난 다음 달부터), 기본 켜짐] */
  const RIP_TABLE = {
    '직원 채용': [['매출이 올라요', 1, 12, 12, 'start', 1], ['재료비가 같이 올라요', -1, 4, 12, 'start', 1],
      ['4대 보험료가 붙어요', -1, 2, 12, 'start', 1], ['일이 나뉘어 영업시간을 늘릴 수 있어요', 1, 3, 6, 'after', 0]],
    '알바 채용': [['피크타임 매출이 올라요', 1, 6, 12, 'start', 1], ['재료비가 같이 올라요', -1, 2, 12, 'start', 1],
      ['교육하는 동안 손이 가요', -1, 2, 2, 'start', 0]],
    '광고비 집행': [['새 손님이 늘어요', 1, 10, 6, 'start', 1], ['재료비가 같이 올라요', -1, 3, 6, 'start', 1],
      ['광고를 멈추면 손님이 줄어요', -1, 4, 6, 'after', 0], ['새 손님이 단골이 되면 더 늘어요', 1, 4, 6, 'after', 0]],
    '커피머신 구매': [['음료 만드는 속도가 빨라져요', 1, 9, 12, 'start', 1], ['전기료가 올라요', -1, 1, 12, 'start', 1],
      ['소모품비가 늘어요', -1, 2, 12, 'start', 1], ['줄이 줄어 손님이 더 앉아요', 1, 3, 12, 'after', 0]],
    '신메뉴 출시': [['메뉴가 다양해져 매출이 올라요', 1, 9, 9, 'start', 1], ['재료 종류가 늘어요', -1, 4, 9, 'start', 1],
      ['준비에 손이 더 가요', -1, 2, 3, 'start', 0]],
    '가격 인상': [['한 잔당 남는 돈이 늘어요', 1, 8, 12, 'start', 1], ['손님이 조금 줄어요', -1, 3, 12, 'start', 1],
      ['단골이 떠날 수도 있어요', -1, 4, 6, 'after', 0]],
    '배달앱 입점': [['배달 매출이 생겨요', 1, 22, 12, 'start', 1], ['수수료가 나가요', -1, 7, 12, 'start', 1],
      ['포장재비가 늘어요', -1, 2, 12, 'start', 1], ['리뷰 이벤트를 하면 더 늘어요', 1, 5, 3, 'after', 0]],
    '대출 상환': [['이자 부담이 줄어요', 1, 4, 12, 'after', 1], ['갚는 동안 여윳돈이 적어요', -1, 3, 12, 'start', 0]],
    '인테리어 공사': [['손님이 더 오래 머물러요', 1, 11, 12, 'after', 1], ['공사하는 동안 장사를 못 해요', -1, 14, 1, 'start', 1],
      ['청소·관리비가 늘어요', -1, 3, 12, 'after', 1]]
  };
  prototypeWindow.cardRipples = function (n) {
    if (RIP_TABLE[n]) return RIP_TABLE[n];
    const eff = prototypeWindow.SIM_EFFECT[n] != null ? prototypeWindow.SIM_EFFECT[n] : 40;
    const p = Math.max(1, Math.min(20, Math.round(Math.abs(eff) / 12)));
    if (eff > 0) return [['매출이 올라요', 1, p + 2, 12, 'start', 1], ['따라오는 비용이 늘어요', -1, Math.max(1, Math.round(p / 2)), 12, 'start', 1],
      ['자리를 잡으면 더 늘어요', 1, Math.max(1, Math.round(p / 2)), 6, 'after', 0]];
    return [['매달 이만큼 빠져요', -1, p, 12, 'start', 1], ['하는 동안 손이 더 가요', -1, 1, 3, 'start', 0]];
  };
  /* 사용자가 만질 수 있는 값 — 켜짐 / 비율 / 기간 */
  /* 표의 항목들을 오르는 쪽(+)과 나가는 쪽(-) 두 묶음으로 모읍니다 */
  prototypeWindow.ripAgg = function (n) {
    const items = prototypeWindow.cardRipples(n);
    const side = sign => {
      const rows = items.filter(r => (sign > 0 ? r[1] > 0 : r[1] < 0));
      if (!rows.length) return { pct: 0, months: 12, when: 'start', labels: [] };
      return {
        pct: rows.reduce((s2, r) => s2 + r[2], 0),
        months: Math.max.apply(null, rows.map(r => r[3])),
        when: rows[0][4],
        labels: rows.map(r => r[0])
      };
    };
    return { up: side(1), down: side(-1) };
  };
  prototypeWindow.ripConfig = function (cards) {
    const out = {};
    cards.forEach(n => {
      const a = prototypeWindow.ripAgg(n);
      out[n] = {
        on: true,
        up: { pct: a.up.pct, months: a.up.months, when: a.up.when },
        down: { pct: a.down.pct, months: a.down.months, when: a.down.when }
      };
    });
    return out;
  };
  prototypeWindow.ripCfgOf = function (n, rip) {
    if (rip && rip[n] && rip[n].up) return rip[n];
    return prototypeWindow.ripConfig([n])[n];
  };
  /* 그 카드의 나비효과가 걸리는 달 구간 */
  prototypeWindow.ripRange = function (spans, plans, n, rip, side) {
    const c = prototypeWindow.ripCfgOf(n, rip)[side];
    if (!c || !c.pct) return null;
    if (c.from != null && c.to != null) return [Math.max(0, c.from), Math.min(11, Math.max(c.from, c.to))];
    if (!c.months) return null;
    const runs = prototypeWindow.simRuns(spans, plans, n);
    const first = runs[0], last = runs[runs.length - 1];
    const from = c.when === 'after' ? Math.min(11, last[1] + 1) : first[0];
    return [from, Math.min(11, from + c.months - 1)];
  };
  /* 달마다 얼마가 오가는지 */
  prototypeWindow.ripDeltas = function (spans, plans, n, rip) {
    const out = new Array(12).fill(0);
    const cfg = prototypeWindow.ripCfgOf(n, rip);
    if (!cfg.on) return out;
    const S = prototypeWindow.SALES_M;
    [['up', 1], ['down', -1]].forEach(([side, sign]) => {
      const c = cfg[side];
      if (!c || !c.pct) return;
      if (c.from != null && c.to != null) {
        /* 사장님이 직접 정한 구간 */
        for (let m = Math.max(0, c.from); m <= Math.min(11, c.to); m++) {
          out[m] += Math.round(S[m] * c.pct / 100) * sign;
        }
        return;
      }
      prototypeWindow.simRuns(spans, plans, n).forEach(([a, b]) => {
        const from = c.when === 'after' ? b + 1 : a;
        for (let k = 0; k < c.months && from + k < 12; k++) {
          const m = from + k;
          out[m] += Math.round(S[m] * c.pct / 100) * sign;
        }
      });
    });
    return out;
  };
  prototypeWindow.ripSideSum = function (spans, plans, n, rip, side) {
    const cfg = prototypeWindow.ripCfgOf(n, rip);
    const one = Object.assign({}, cfg, { on: true });
    one.up = side === 'up' ? cfg.up : { pct: 0, months: 0, when: 'start', from: null, to: null };
    one.down = side === 'down' ? cfg.down : { pct: 0, months: 0, when: 'start', from: null, to: null };
    return prototypeWindow.ripDeltas(spans, plans, n, Object.assign({}, rip, { [n]: one })).reduce((s2, v) => s2 + v, 0);
  };

  /* 카드가 끝난 다음 달부터 매달 남는 효과 (만원) */
  prototypeWindow.SIM_EFFECT = { '직원 채용': 60, '알바 채용': 24, '급여 인상 · 보너스': 18, '근무시간 변경': 22, '외주 활용': 12,
    '커피머신 구매': 84, '장비 렌탈': 20, '인테리어 공사': 96, '매장 확장 · 이전': 180, '리모델링 · 유지보수': 40,
    '광고비 집행': 80, '배달앱 입점': 176, '신메뉴 출시': 70, '가격 인상': 76, '멤버십 · 쿠폰': 32,
    '대출 상환': 45, '추가 대출': -45, '임대료 재계약': 20, '보험 · 세금 정리': 12,
    '원재료 거래처 변경': 36, '대량 선구매': 48, '재고 관리 개선': 30,
    '원재료비 상승': -70, '정산 지연': -12, '매출 급감': -120, '돌발 지출': 0 };
  const SIM_ICON = { '직원 채용': 'people', '알바 채용': 'people', '급여 인상 · 보너스': 'people',
    '커피머신 구매': 'store', '인테리어 공사': 'store', '장비 렌탈': 'store', '매장 확장 · 이전': 'store',
    '광고비 집행': 'megaphone', '배달앱 입점': 'megaphone', '신메뉴 출시': 'megaphone', '가격 인상': 'megaphone',
    '대출 상환': 'money', '추가 대출': 'money', '임대료 재계약': 'money' };
  const simCost = n => (prototypeWindow.SIM_MONEY[n] != null ? prototypeWindow.SIM_MONEY[n] : -150);
  const simLift = n => (prototypeWindow.SIM_EFFECT[n] != null ? prototypeWindow.SIM_EFFECT[n] : 40);

  /* 저장한 계획 목록도 리포트와 같은 식으로 계산합니다 */
  prototypeWindow.simPlanStats = function (cards) {
    if (!cards || !cards.length) return null;
    const out = SIM_BASE.slice();
    cards.forEach(([n, a, b, len, offs]) => {
      const L = len || (b - a + 1);
      const runs = (offs && offs.length ? offs : [0])
        .map(o => [a + o, Math.min(11, a + o + L - 1)]).filter(r => r[0] <= 11);
      runs.forEach(([ra, rb]) => { for (let m = ra; m <= rb; m++) out[m] += simCost(n); });
      const last = runs[runs.length - 1][1];
      for (let m = last + 1; m < 12; m++) out[m] += simLift(n);
    });
    const from = Math.min.apply(null, cards.map(c => c[1]));
    let lv = out[from], li = from;
    for (let k = from; k < 12; k++) if (out[k] < lv) { lv = out[k]; li = k; }
    return { low: lv, lowM: li, end: out[11] };
  };

  /* 카드 하나가 차지하는 모든 구간 — 회차 길이는 기간 정하기에서 정한 len을 씁니다 */
  prototypeWindow.simRunLen = function (spans, plans, n) {
    const p = plans && plans[n];
    if (p && p.len) return p.len;
    const sp = (spans && spans[n]) || [2, 3];
    return sp[1] - sp[0] + 1;
  };
  prototypeWindow.simRuns = function (spans, plans, n) {
    const sp = (spans && spans[n]) || [2, 3];
    const p = plans && plans[n];
    const len = prototypeWindow.simRunLen(spans, plans, n);
    /* 유형에 맞는 최적 배치 하나만 보여줍니다 — 기간은 그대로, 시작 월은 하나 */
    const offs = [0];
    return offs.map(o => [sp[0] + o, Math.min(11, sp[0] + o + len - 1)]).filter(r => r[0] <= 11);
  };

  prototypeWindow.SimReport = function SimReport({ onEdit, onSave, picked, spans, plans, ripples, type = '지키기형', pct = 30, hideTopEdit }) {
    /* 리포트가 화면에 있고 아직 끝이 아닐 때만 아래 화살표를 띄웁니다 */
    const rootRef = React.useRef(null);
    const [cue, setCue] = React.useState(false);
    React.useEffect(() => {
      const tick = () => {
        const el = rootRef.current;
        if (!el) return;
        const r = el.getBoundingClientRect();
        const vh = prototypeWindow.innerHeight;
        setCue(r.top < vh - 80 && r.bottom - vh > 180);
      };
      tick();
      prototypeWindow.addEventListener('scroll', tick, { passive: true });
      prototypeWindow.addEventListener('resize', tick);
      return () => { prototypeWindow.removeEventListener('scroll', tick); prototypeWindow.removeEventListener('resize', tick); };
    }, []);
    const M = prototypeWindow.SIM_MONTHS;
    const CARDS = picked && picked.length ? picked : ['가격 인상', '광고비 집행', '신메뉴 출시', '대출 상환', '직원 채용', '커피머신 구매'];
    const SPAN = spans || Object.fromEntries(CARDS.map((n, k) => [n, [2 + (k % 6), 3 + (k % 6)]]));
    /* 배치 화면과 같은 기준 — 지키기형은 달마다 매출의 pct%, 최고 매출형은 0 */
    const keepMode = type !== '최고 매출형';
    const TGT = prototypeWindow.SALES_M.map(v => (keepMode ? Math.round(v * pct / 100) : 0));
    const FLOOR = Math.round(TGT.reduce((s2, v) => s2 + v, 0) / 12);
    const GOAL = keepMode ? '매출의 ' + pct + '% 남기기' : '마이너스만 막기';

    /* 배치 화면과 같은 계산 — 반복 회차마다 월 금액이 그대로 빠집니다 */
    const runsOf = (sp, n) => prototypeWindow.simRuns(sp, plans, n);
    /* 회차 사이의 빈 달에는 그 카드가 돌지 않습니다 */
    const inRun = (n, m) => runsOf(SPAN, n).some(([ra, rb]) => m >= ra && m <= rb);
    const planOf = sp => {
      const out = SIM_BASE.slice();
      CARDS.forEach(n => {
        runsOf(sp, n).forEach(([a, b]) => { for (let m = a; m <= b; m++) out[m] += simCost(n); });
        const d = prototypeWindow.ripDeltas(sp, plans, n, ripples);
        for (let m = 0; m < 12; m++) out[m] += d[m];
      });
      return out;
    };
    const PLAN = React.useMemo(() => planOf(SPAN), [CARDS.join(), JSON.stringify(SPAN)]);

    /* 첫 카드를 놓기 전 달은 계획과 무관하니 판정에서 뺍니다 */
    const firstA = Math.min(...CARDS.map(n => (SPAN[n] || [2, 3])[0]));
    const lowFrom = (arr, from) => {
      const f = from == null ? firstA : from;
      let li = f, lv = arr[f];
      for (let k = f; k < 12; k++) if (arr[k] < lv) { lv = arr[k]; li = k; }
      return [lv, li];
    };
    const [low, lowM] = lowFrom(PLAN);
    const ga = w => {
      const c = w.charCodeAt(w.length - 1) - 0xAC00;
      if (c < 0 || c > 11171) return '가';
      return c % 28 ? '이' : '가';
    };
    const eul = w => {
      const c = w.charCodeAt(w.length - 1) - 0xAC00;
      if (c < 0 || c > 11171) return '를';
      return c % 28 ? '을' : '를';
    };

    /* 카드를 옮겨 실제로 다시 계산해 본 대안 */
    const SUGG = React.useMemo(() => {
      const act = CARDS.filter(n => inRun(n, lowM));
      const out = [];
      (act.length ? act : CARDS).forEach(n => {
        const [a, b] = SPAN[n] || [2, 3], w = prototypeWindow.simRunLen(SPAN, plans, n) - 1;
        let best = null;
        for (let na = 0; na <= 11 - w; na++) {
          if (na === a) continue;
          const cand = Object.assign({}, SPAN, { [n]: [na, na + w] });
          /* 옮긴 배치의 첫 카드 달부터 다시 훑어야 그 달의 지출이 보입니다 */
          const cf = Math.min(...CARDS.map(m2 => (cand[m2] || [2, 3])[0]));
          const l = lowFrom(planOf(cand), cf)[0];
          if (!best || l > best[1]) best = [na, l];
        }
        if (best && best[1] > low) out.push([n, best[0], best[1] - low]);
      });
      return out.sort((x, y) => y[2] - x[2]).slice(0, 3);
    }, [CARDS.join(), JSON.stringify(SPAN), lowM]);
    const endGap = PLAN[11] - SIM_BASE[11];
    const under = PLAN.filter((v, m) => v < TGT[m]).length;
    const zero = PLAN.filter(v => v < 0).length;
    const verdict = zero ? ['위험해요', 'var(--money-out)'] : under ? ['조심해야 해요', 'var(--brand)'] : ['무너지지 않아요', 'var(--money-in)'];
    const headline = zero
      ? M[lowM] + '에 잔액이 0원 아래로 내려가요. 이 배치는 그대로 쓰기 어려워요.'
      : under
        ? M[lowM] + '에는 남기려던 ' + TGT[lowM].toLocaleString() + '만원(그 달 매출의 ' + pct + '%)을 못 남겨요. 카드 하나만 옮기면 달라져요.'
        : keepMode
          ? '가장 적게 남는 ' + M[lowM] + '에도 ' + low.toLocaleString() + '만원이 남아 12개월 모두 매출의 ' + pct + '%를 남겨요.'
          : '1년 내내 잔액이 마이너스로 내려가지 않아요.';

    /* 카드별 1년 영향 */
    const CONTRIB = CARDS.map(n => {
      const runs = runsOf(SPAN, n);
      const [a, b] = runs[0];
      const last = runs[runs.length - 1][1];
      const v = simCost(n) * runs.length
        + prototypeWindow.ripDeltas(SPAN, plans, n, ripples).reduce((s2, x) => s2 + x, 0);
      const when = runs.length > 1
        ? prototypeWindow.simRunLen(SPAN, plans, n) + '달씩 ' + runs.length + '회 · ' + M[a] + ' 시작'
        : M[a] + ' – ' + M[b] + ' 실행';
      return [n, v, when + ' · 이후 매달 ' + (simLift(n) > 0 ? '+' : '') + simLift(n) + '만원', SIM_ICON[n] || 'box', a, last];
    }).sort((x, y) => y[1] - x[1]);
    const contribMax = Math.max(1, ...CONTRIB.map(c => Math.abs(c[1])));
    const contribSum = CONTRIB.reduce((a2, c) => a2 + c[1], 0);

    /* 유형에 맞았나 */
    const growCards = CARDS.filter(n => simLift(n) >= 70).length;
    const bigOnce = CARDS.filter(n => simCost(n) <= -300).length;
    const FIT = {
      '지키기형': [['통장이 마이너스가 안 돼요', zero === 0], ['12개월 모두 매출의 ' + pct + '%를 남겨요', under === 0], ['한 번에 300만원 넘는 지출이 없어요', bigOnce === 0]],
      '최고 매출형': [['통장이 마이너스가 안 돼요', zero === 0], ['매출을 늘리는 카드가 2장 이상이에요', growCards >= 2], ['아무것도 안 했을 때보다 1년 뒤 돈이 많아요', endGap >= 0]],
      안정형: [['잔액이 0원 아래로 안 내려가요', zero === 0], ['지키고 싶은 ' + FLOOR + '만원을 지켜요', under === 0], ['한 번에 300만원 넘는 지출이 없어요', bigOnce === 0]],
      균형형: [['잔액이 0원 아래로 안 내려가요', zero === 0], ['지키고 싶은 ' + FLOOR + '만원을 지켜요', under === 0], ['1년 뒤에 카드를 하나도 카드를 안 했을 때보다 많아요', endGap >= 0]],
      성장형: [['매출을 늘리는 카드가 2장 이상이에요', growCards >= 2], ['1년 뒤에 카드를 하나도 카드를 안 했을 때보다 많아요', endGap >= 0], ['잔액이 0원 아래로 안 내려가요', zero === 0]]
    }[type] || [];
    const fitOk = FIT.filter(f => f[1]).length;

    const risky = under > 0 || low < TGT[lowM] * 1.15 || low < SIM_PAST[11];
    const [openM, setOpenM] = React.useState(lowM);
    const [table, setTable] = React.useState(false);

    React.useEffect(() => setOpenM(lowM), [lowM]);

    /* 들어오면 순서대로 살아납니다 */
    const [t, setT] = React.useState(0);
    React.useEffect(() => {
      let raf, t0;
      const tick = now => {
        if (!t0) t0 = now;
        const p = Math.min(1, (now - t0) / 1500);
        setT(1 - Math.pow(1 - p, 3));
        if (p < 1) raf = requestAnimationFrame(tick);
      };
      raf = requestAnimationFrame(tick);
      return () => cancelAnimationFrame(raf);
    }, []);
    const num = (n, unit) => Math.round(n * t).toLocaleString() + unit;
    const won = n => (n > 0 ? '+' : n < 0 ? '-' : '') + Math.abs(n * 10000).toLocaleString() + '원';

    /* 그래프 좌표 — 지난 1년 + 앞으로 1년 */
    /* 축은 실제 잔액 범위로만 잡습니다 — 기준선을 넣으면 선들이 눌립니다 */
    const ALL = [...SIM_PAST, ...PLAN, ...SIM_BASE];
    const dMax = Math.max(...ALL), dMin = Math.min(...ALL), pad = (dMax - dMin) * 0.12;
    const hi = dMax + pad, lo = dMin - pad;
    const floorIn = FLOOR >= lo && FLOOR <= hi;
    const ticks = [dMin, (dMin + dMax) / 2, dMax].map(v => Math.round(v / 100) * 100)
      .filter(v => !floorIn || Math.abs(v - FLOOR) > (hi - lo) * 0.06);
    const H = 240, W = 1180, N = 12;
    const px = k => (k * W) / (N - 1);
    const py = v => H - ((v - lo) / (hi - lo)) * H;
    const path = (arr, off) => arr.map((v, k) => (k ? 'L' : 'M') + px(k + (off || 0)) + ' ' + py(v)).join(' ');

    const Chapter = ({ n, title, note, right }) => (
      <span style={{ display: 'flex', alignItems: 'baseline', gap: 14, paddingTop: 26 }}>
        <span style={{ font: 'var(--fw-bold) 14px/1.3 var(--font-num)', color: 'var(--ink-300)', flex: '0 0 auto' }}>{n}</span>
        <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
          <span style={{ font: '700 23px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>{title}</span>
          {note ? <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span> : null}
        </span>
        {right}
      </span>
    );

    return (
      <div ref={rootRef} style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 40 }}>
        {/* 계속 내려보라는 신호 — 오른쪽 아래에 떠 있습니다 */}
        <span aria-hidden="true" style={{
          position: 'fixed', right: 0, bottom: 0, zIndex: 99, width: 132, height: 148,
          display: 'flex', alignItems: 'flex-end', justifyContent: 'center', paddingBottom: 26,
          boxSizing: 'border-box', pointerEvents: 'none',
          background: 'linear-gradient(to top, rgba(250,249,246,.96) 0%, rgba(250,249,246,.72) 46%, rgba(250,249,246,0) 100%)',
          opacity: cue ? 1 : 0, transition: 'opacity .3s'
        }}>
          <span style={{ position: 'relative', display: 'inline-flex', width: 40, height: 40 }}>
            <span style={{
              position: 'absolute', inset: 0, borderRadius: 20,
              border: '1px solid var(--brand)', opacity: .35,
              animation: 'lfCueRing 1.6s ease-out infinite'
            }} />
            <span style={{
              position: 'relative', width: 40, height: 40, borderRadius: 20, boxSizing: 'border-box',
              display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
              background: 'var(--brand)', color: 'var(--white)', font: 'var(--fw-bold) 16px/1 var(--font-ui)',
              animation: 'lfScrollHint 1.4s ease-in-out infinite'
            }}>↓</span>
          </span>
        </span>


        {/* 판정 */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 34, paddingBottom: 30, borderBottom: '1px solid var(--line)' }}>

          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 8 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
              <span style={{
                display: 'inline-flex', alignItems: 'center', padding: '4px 10px',
                background: verdict[1], color: 'var(--white)',
                font: 'var(--fw-bold) 11px/1.5 var(--font-ui)', letterSpacing: '.04em'
              }}>{verdict[0]}</span>
              <span style={{ flex: 1, font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                {type} · 카드 {CARDS.length}장 · 앞으로 12개월
              </span>
              {hideTopEdit ? null : <Button variant="secondary" size="lg" icon="‹" onClick={onEdit}>배치 다시 하기</Button>}
            </span>
            <span style={{ font: '700 27px/1.5 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', textWrap: 'pretty' }}>
              {headline}
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.8 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
              고른 카드 {CARDS.length}장을 놓은 대로 통장을 계산했어요. 가장 적게 남는 달에 {low.toLocaleString()}만원이 남고,
              1년 뒤에는 카드를 하나도 안 했을 때보다 {Math.abs(endGap).toLocaleString()}만원 {endGap >= 0 ? '많아요' : '적어요'}.
            </span>
          </span>
        </div>

        {/* 01 세 장면 + 유형 적합도 */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
          <Chapter n="01" title="시뮬레이션 예측 · 통장은 이렇게 흘러갈 것 같아요"
            note="확정된 미래가 아니라, 고른 카드를 그대로 실행했을 때의 예측값이에요. 실제와 다를 수 있어요."
            right={<span style={{
              display: 'inline-flex', alignItems: 'center', padding: '4px 9px', border: '1px solid var(--line-strong)',
              font: 'var(--fw-bold) 10px/1.5 var(--font-ui)', color: 'var(--text-muted)', letterSpacing: '.04em'
            }}>예측값</span>} />
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 300px', gap: 16, alignItems: 'stretch' }}>
            <div style={{ display: 'flex', alignItems: 'stretch' }}>
              {[['오늘 잔액 · 실제 기록', SIM_PAST[11], '지금 통장에 있는 돈', 'var(--text-title)', 0],
                [M[lowM] + ' · 가장 적게 남는 달 · 예측', low, risky ? '이 계획에서 가장 조심할 달' : '가장 적을 때도 지금보다 많아요', risky ? 'var(--brand)' : 'var(--text-title)', 1],
                ['1년 뒤 잔액 · 예측', PLAN[11], endGap >= 0 ? '카드를 하나도 안 했을 때보다 ' + endGap.toLocaleString() + '만원 많아요' : '카드를 하나도 안 했을 때보다 ' + Math.abs(endGap).toLocaleString() + '만원 적어요',
                  endGap >= 0 ? 'var(--money-in)' : 'var(--money-out)', 2]
              ].map(([label, v, note, color, k]) => (
                <React.Fragment key={label}>
                  {k ? (
                    <span style={{ flex: '0 0 auto', width: 44, display: 'flex', alignItems: 'center', justifyContent: 'center', opacity: Math.min(1, t * 2.6 - k * 0.5) }}>
                      <span style={{ font: 'var(--fw-regular) 20px/1 var(--font-ui)', color: 'var(--ink-300)' }}>→</span>
                    </span>
                  ) : null}
                  <span style={{
                    flex: 1, minWidth: 0, boxSizing: 'border-box',
                    display: 'flex', flexDirection: 'column', gap: 7, padding: '22px 22px',
                    border: '1px solid ' + (k === 1 && risky ? 'var(--brand)' : 'var(--line)'),
                    opacity: Math.min(1, t * 2.8 - k * 0.5),
                    transform: 'translateY(' + (1 - Math.min(1, t * 2.8 - k * 0.5)) * 10 + 'px)'
                  }}>
                    <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: k === 1 && risky ? 'var(--brand)' : 'var(--text-muted)', letterSpacing: '.04em' }}>{label}</span>
                    <span style={{ font: '700 28px/1.15 var(--font-num)', color, fontVariantNumeric: 'tabular-nums' }}>{num(v, '만원')}</span>
                    <span style={{ font: 'var(--fw-regular) 12px/1.6 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>{note}</span>
                  </span>
                </React.Fragment>
              ))}
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: '22px 22px', boxSizing: 'border-box', border: '1px solid var(--line)' }}>
              <span style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
                <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{type}에 맞았나요</span>
                <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', color: fitOk === FIT.length ? 'var(--money-in)' : 'var(--brand)' }}>{fitOk}/{FIT.length}</span>
              </span>
              {FIT.map(([label, ok], k) => (
                <span key={label} style={{ display: 'flex', alignItems: 'flex-start', gap: 9, paddingTop: k ? 0 : 2 }}>
                  <span style={{
                    width: 17, height: 17, flex: '0 0 auto', borderRadius: 9, marginTop: 1, boxSizing: 'border-box',
                    display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                    background: ok ? 'var(--money-in)' : 'transparent',
                    border: '1px solid ' + (ok ? 'var(--money-in)' : 'var(--line-strong)'),
                    color: ok ? 'var(--white)' : 'var(--ink-300)', font: 'var(--fw-bold) 9px/1 var(--font-ui)'
                  }}>{ok ? '✓' : '·'}</span>
                  <span style={{
                    flex: 1, minWidth: 0, font: 'var(--fw-regular) 12px/1.6 var(--font-ui)',
                    color: ok ? 'var(--text-body)' : 'var(--text-muted)', textWrap: 'pretty'
                  }}>{label}</span>
                </span>
              ))}
            </div>
          </div>
        </div>

        {/* 02 작년 실적 위에 시뮬레이션 결과를 겹쳐서 */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <Chapter n="02" title="작년과 겹쳐 보기"
            note={'같은 12개월(' + M[0] + '–' + M[11] + ') 위에 작년 실적과 시뮬레이션 결과를 겹쳐 놓았어요. 붉은 선이 이번 계획이에요.'}
            right={<button type="button" onClick={() => setTable(v => !v)} style={{
              all: 'unset', cursor: 'pointer', padding: '7px 13px', border: '1px solid var(--line-strong)',
              font: 'var(--fw-bold) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-body)'
            }}>{table ? '표 접기' : '달마다 숫자로 보기'}</button>} />

          <span style={{ display: 'flex', gap: 18, alignItems: 'center', font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
            {[['이 계획대로 할 때 · 예측', '#E8442C', 3, false], ['작년 같은 달 · 실제 기록', '#9A9791', 2, true]].map(([t2, c, h, dash]) => (
              <span key={t2} style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                <span style={{
                  width: 16, height: dash ? 0 : h, background: dash ? 'transparent' : c,
                  borderTop: dash ? '2px dashed ' + c : 'none', flex: '0 0 auto'
                }} />
                <span style={{ color: c === '#E8442C' ? 'var(--brand)' : 'var(--text-muted)', fontWeight: c === '#E8442C' ? 700 : 400 }}>{t2}</span>
              </span>
            ))}
            <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
              <span style={{ width: 16, borderTop: '1px dashed var(--money-in)', flex: '0 0 auto' }} />
              <span>{keepMode ? '남기려는 돈 · 매출의 ' + pct + '% (평균 ' + FLOOR.toLocaleString() + '만원)' : '마이너스 방지선 0만원'}</span>
            </span>
            <span style={{ marginLeft: 'auto' }}>단위: 만원</span>
          </span>

          <div style={{ position: 'relative', height: H }}>
            <span style={{ position: 'absolute', left: 0, right: 0, top: floorIn ? py(FLOOR) : H, borderTop: '1px dashed var(--money-in)' }} />
            <span style={{
              position: 'absolute', left: 0, top: (floorIn ? py(FLOOR) : H) - 15, padding: '2px 6px',
              background: 'var(--money-in)', color: 'var(--white)', font: 'var(--fw-bold) 9px/1.5 var(--font-ui)'
            }}>{floorIn ? '' : '이 아래로 안 내려가요 · '}{GOAL} · 평균 {FLOOR.toLocaleString()}만원</span>

            {ticks.map(v => (
              <span key={v} style={{ position: 'absolute', left: 0, right: 0, top: py(v), borderTop: '1px solid var(--line-soft)' }} />
            ))}
            <svg viewBox={'0 0 ' + W + ' ' + H} preserveAspectRatio="none" style={{ position: 'absolute', inset: 0, width: '100%', height: '100%' }} aria-hidden="true">
              <path d={path(PLAN, 0) + ' L ' + W + ' ' + H + ' L 0 ' + H + ' Z'} fill="#E8442C"
                opacity={0.09 * Math.max(0, Math.min(1, t * 2 - 0.8))} stroke="none" />
              <path d={path(SIM_PAST, 0)} fill="none" stroke="#9A9791" strokeWidth="1.8" strokeDasharray="6 5"
                strokeLinecap="round" strokeLinejoin="round" vectorEffect="non-scaling-stroke"
                opacity={Math.max(0, Math.min(1, t * 2.2))} />
              <path d={path(PLAN, 0)} fill="none" stroke="#E8442C" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round"
                vectorEffect="non-scaling-stroke" pathLength="1" strokeDasharray="1"
                strokeDashoffset={1 - Math.max(0, Math.min(1, t * 2 - 0.8))} />
            </svg>
            {ticks.map(v => (
              <span key={'l' + v} style={{
                position: 'absolute', right: 2, top: py(v) - 13,
                font: 'var(--fw-regular) 9px/1 var(--font-num)', color: 'var(--ink-300)'
              }}>{v.toLocaleString()}</span>
            ))}

            <span style={{ position: 'absolute', inset: 0, display: 'flex' }}>
              {M.map((m, k) => {
                const on = openM === k;
                return (
                  <button type="button" key={m} onClick={() => setOpenM(k)} style={{
                    all: 'unset', cursor: 'pointer', flex: 1, minWidth: 0, position: 'relative', height: '100%',
                    background: on ? 'rgba(23,21,20,.07)' : 'transparent',
                    boxShadow: on ? 'inset 1px 0 0 var(--ink-900), inset -1px 0 0 var(--ink-900)' : 'none'
                  }}>
                    {on ? (
                      <span style={{
                        position: 'absolute', left: '50%', top: -1, transform: 'translateX(-50%)',
                        whiteSpace: 'nowrap', padding: '3px 8px', background: 'var(--ink-900)', color: 'var(--white)',
                        font: 'var(--fw-bold) 9px/1.5 var(--font-ui)', letterSpacing: '.04em'
                      }}>지금 보는 달</span>
                    ) : null}
                    <span style={{
                      position: 'absolute', left: '50%', top: py(PLAN[k]),
                      width: k === lowM ? 12 : 8, height: k === lowM ? 12 : 8,
                      marginLeft: k === lowM ? -6 : -4, marginTop: k === lowM ? -6 : -4, borderRadius: 7,
                      background: 'var(--brand)', border: k === lowM ? '2px solid var(--white)' : 'none',
                      boxShadow: k === lowM ? '0 0 0 2px var(--brand)' : 'none',
                      opacity: Math.max(0, Math.min(1, t * 2.2 - 1))
                    }} />
                    {k === lowM ? (
                      <span style={{
                        position: 'absolute', left: '50%', top: py(low) - 42, transform: 'translateX(-50%)',
                        whiteSpace: 'nowrap', padding: '4px 9px', background: 'var(--brand)', color: 'var(--white)',
                        font: 'var(--fw-bold) 10px/1.5 var(--font-ui)',
                        opacity: Math.max(0, Math.min(1, t * 2.4 - 1.4))
                      }}>가장 적게 남는 {low.toLocaleString()}만원</span>
                    ) : null}
                  </button>
                );
              })}
            </span>
          </div>

          <span style={{ display: 'flex' }}>
            {M.map((m, k) => (
              <span key={m} style={{
                flex: 1, textAlign: 'center',
                font: 'var(--fw-' + (openM === k ? 'bold' : 'regular') + ') 11px/1 var(--font-ui)',
                color: openM === k ? 'var(--text-title)' : 'var(--text-muted)'
              }}>{m}</span>
            ))}
          </span>

          {/* 고른 달 */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 20, padding: '16px 20px', background: 'var(--ivory-100)' }}>
            <span style={{ font: '700 17px/1 var(--font-ui)', color: 'var(--text-title)', flex: '0 0 auto' }}>{M[openM]}</span>
            <span style={{ flex: 1, minWidth: 0, display: 'flex', flexWrap: 'wrap', gap: 12 }}>
              {(() => {
                const act = CARDS.filter(n => runsOf(SPAN, n).some(([ra, rb]) => openM >= ra && openM <= rb));
                return act.length ? act.map(n => {
                  const per = simCost(n);
                  return (
                    <span key={n} style={{ display: 'inline-flex', alignItems: 'center', gap: 6 }}>
                      <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{n}</span>
                      <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.3 var(--font-num)', color: per >= 0 ? 'var(--money-in)' : 'var(--money-out)' }}>
                        {(per >= 0 ? '+' : '') + per}만원
                      </span>
                    </span>
                  );
                }) : <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>이 달에는 실행하는 카드가 없어요.</span>;
              })()}
            </span>
            {[['작년 같은 달 · 실제', SIM_PAST[openM].toLocaleString() + '만원', 'var(--text-muted)'],
              ['이 계획대로 할 때 · 예측', PLAN[openM].toLocaleString() + '만원', 'var(--brand)'],
              ['카드를 안 할 때 · 예측', SIM_BASE[openM].toLocaleString() + '만원', 'var(--text-muted)'],
              ['계획으로 달라지는 돈', (PLAN[openM] - SIM_BASE[openM] > 0 ? '+' : '') + (PLAN[openM] - SIM_BASE[openM]).toLocaleString() + '만원',
                PLAN[openM] - SIM_BASE[openM] >= 0 ? 'var(--money-in)' : 'var(--money-out)']].map(([k, v, c]) => (
              <span key={k} style={{ flex: '0 0 auto', display: 'flex', flexDirection: 'column', gap: 3, alignItems: 'flex-end' }}>
                <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                <span style={{ font: 'var(--fw-bold) var(--fs-body)/1 var(--font-num)', color: c, fontVariantNumeric: 'tabular-nums' }}>{v}</span>
              </span>
            ))}
          </div>

          {table ? (
            <div style={{ display: 'flex', flexDirection: 'column', animation: 'lfCollapse .22s cubic-bezier(.2,.8,.2,1) both' }}>
              <span style={{
                display: 'flex', alignItems: 'flex-end', gap: 14, padding: '4px 12px 9px',
                font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)',
                borderBottom: '1px solid var(--ink-900)'
              }}>
                <span style={{ width: 40 }}>달</span>
                <span style={{ flex: 1 }}>이 달에 실행하는 카드</span>
                <span style={{ width: 104, textAlign: 'right', display: 'flex', flexDirection: 'column', gap: 2 }}>
                  <span style={{ font: 'var(--fw-bold) 11px/1.3 var(--font-ui)', color: 'var(--brand)' }}>이 계획대로 할 때</span>
                  <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--ink-300)' }}>예측</span>
                </span>
                <span style={{ width: 104, textAlign: 'right', display: 'flex', flexDirection: 'column', gap: 2 }}>
                  <span>카드를 안 할 때</span>
                  <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--ink-300)' }}>예측</span>
                </span>
                <span style={{ width: 96, textAlign: 'right', display: 'flex', flexDirection: 'column', gap: 2 }}>
                  <span>계획으로 달라지는 돈</span>
                  <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--ink-300)' }}>두 값의 차이</span>
                </span>
              </span>
              {M.map((m, k) => {
                const gap = PLAN[k] - SIM_BASE[k];
                const act = CARDS.filter(n => inRun(n, k));
                return (
                  <button type="button" key={m} onClick={() => setOpenM(k)} style={{
                    all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 14, padding: '11px 12px',
                    borderTop: k ? '1px solid var(--line-soft)' : 'none',
                    background: openM === k ? 'var(--ivory-100)' : 'transparent',
                    boxShadow: k === lowM ? 'inset 2px 0 0 var(--brand)' : 'none'
                  }}>
                    <span style={{
                      width: 40, font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)',
                      color: k === lowM ? 'var(--brand)' : 'var(--text-title)'
                    }}>{m}</span>
                    <span style={{
                      flex: 1, minWidth: 0, font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)',
                      color: act.length ? 'var(--text-body)' : 'var(--ink-300)'
                    }}>{act.join(' · ') || '없음'}</span>
                    <span style={{
                      width: 104, textAlign: 'right', font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)',
                      fontVariantNumeric: 'tabular-nums', color: 'var(--text-title)'
                    }}>{PLAN[k].toLocaleString()}</span>
                    <span style={{
                      width: 104, textAlign: 'right', font: 'var(--fw-regular) var(--fs-sm)/1 var(--font-num)',
                      fontVariantNumeric: 'tabular-nums', color: 'var(--text-muted)'
                    }}>{SIM_BASE[k].toLocaleString()}</span>
                    <span style={{
                      width: 96, textAlign: 'right', font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                      color: gap > 0 ? 'var(--money-in)' : gap < 0 ? 'var(--money-out)' : 'var(--ink-300)'
                    }}>{gap === 0 ? '—' : (gap > 0 ? '+' : '') + gap.toLocaleString()}</span>
                  </button>
                );
              })}
              <span style={{ borderTop: '1px solid var(--line)' }} />
            </div>
          ) : null}
        </div>

        {/* 03 원인과 대안 */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
          <Chapter n="03" title="왜 이렇게 됐고, 어떻게 개선하면 좋을까?" />
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16, alignItems: 'stretch' }}>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12, padding: 26, boxSizing: 'border-box', border: '1px solid ' + (risky ? 'var(--brand)' : 'var(--line-strong)') }}>
              <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <span style={{ width: 5, height: 5, borderRadius: 3, background: risky ? 'var(--brand)' : 'var(--ink-900)' }} />
                <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: risky ? 'var(--brand)' : 'var(--text-title)', letterSpacing: '.04em' }}>{risky ? '가장 조심할 달' : '가장 적게 남는 달'} · {M[lowM]}</span>
              </span>
              <span style={{ font: '700 22px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>{low.toLocaleString()}만원만 남아요</span>
              <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.8 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
                {(() => {
                  const act = CARDS.filter(n => inRun(n, lowM));
                  if (!act.length) return '이 달에는 실행하는 카드가 없어요. 지난 1년 기록에서도 이 달은 매출이 낮은 편이라 남는 돈이 적어요.';
                  if (act.length === 1) return act[0] + ga(act[0]) + ' 이 달에 들어와요. 여기에 갑작스러운 지출이 겹치면 ' + TGT[lowM].toLocaleString() + '만원을 못 남길 수 있어요.';
                  return act.join('과 ') + ga(act[act.length - 1]) + ' 같은 달에 겹쳐요. 이 달에 갑작스러운 지출이 생기면 ' + TGT[lowM].toLocaleString() + '만원을 못 남길 수 있어요.';
                })()}
              </span>
              <span style={{ display: 'flex', flexDirection: 'column', paddingTop: 4 }}>
                {[[(lowM ? M[lowM - 1] : '작년 12월') + ' 말 잔액', (lowM ? PLAN[lowM - 1] : SIM_PAST[11]).toLocaleString() + '만원'],
                  [M[lowM] + '에 오간 돈', ((low - (lowM ? PLAN[lowM - 1] : SIM_PAST[11])) > 0 ? '+' : '') + (low - (lowM ? PLAN[lowM - 1] : SIM_PAST[11])).toLocaleString() + '만원'],
                  [M[lowM] + ' 말 잔액', low.toLocaleString() + '만원']].map(([k, v], idx) => (
                  <span key={k} style={{
                    display: 'flex', alignItems: 'baseline', gap: 10, padding: '9px 0',
                    borderTop: '1px solid ' + (idx ? 'var(--line-soft)' : 'var(--line)')
                  }}>
                    <span style={{ flex: 1, font: 'var(--fw-regular) var(--fs-xs)/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                    <span style={{
                      font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                      color: v.startsWith('-') ? 'var(--money-out)' : 'var(--text-title)'
                    }}>{v}</span>
                  </span>
                ))}
              </span>
            </div>

            <div style={{ display: 'flex', flexDirection: 'column', gap: 14, padding: 26, boxSizing: 'border-box', border: '2px solid var(--money-in)' }}>
              <span style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span style={{ width: 5, height: 5, borderRadius: 3, background: 'var(--money-in)' }} />
                  <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: 'var(--money-in)', letterSpacing: '.04em' }}>개선 방법</span>
                </span>
                <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)', paddingTop: 2 }}>이렇게 바꿔보면</span>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                  카드를 한 장씩 다른 달로 옮겨 다시 계산해봤어요. 눌러서 그 배치로 이어서 고칠 수 있어요.
                </span>
              </span>
              {SUGG.length ? SUGG.map(([n, at, gain], k) => (
                <button type="button" key={n} onClick={onEdit} style={{
                  all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 12,
                  padding: '13px 0', borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
                }}>
                  <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                    <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.35 var(--font-ui)', color: 'var(--text-title)' }}>
                      {n}{eul(n)} {M[at]}로 옮기면
                    </span>
                    <span style={{ font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>
                      가장 적게 남는 달이 {(low + gain).toLocaleString()}만원으로 올라가요
                    </span>
                  </span>
                  <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', whiteSpace: 'nowrap', color: 'var(--money-in)' }}>
                    +{gain.toLocaleString()}만원
                  </span>
                </button>
              )) : (
                <span style={{
                  padding: '16px 0', borderTop: '1px solid var(--line)',
                  font: 'var(--fw-regular) var(--fs-sm)/1.7 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty'
                }}>
                  지금 배치가 가장 안전해요. 카드를 어느 달로 옮겨봐도 가장 적게 남는 달이 더 좋아지지 않았어요.
                </span>
              )}
            </div>
          </div>

          {/* 카드별 영향 */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14, paddingTop: 8 }}>
            <span style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
              <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 4 }}>
                <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>어느 카드 때문에 이렇게 됐나</span>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                  왼쪽은 돈이 나간 카드, 오른쪽은 돈을 벌어온 카드예요. 실행 비용과 그 뒤에 쌓인 매출 효과를 더한 값이에요.
                </span>
              </span>
              <span style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>1년 동안 쌓인 영향</span>
                <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1 var(--font-num)', color: contribSum >= 0 ? 'var(--money-in)' : 'var(--money-out)' }}>{won(contribSum)}</span>
              </span>
            </span>
            <div style={{ display: 'flex', flexDirection: 'column' }}>
              {CONTRIB.map(([name, v, note, ic], k) => {
                const w = (Math.abs(v) / contribMax) * 100 * Math.min(1, Math.max(0, t * 1.8 - k * 0.08));
                return (
                  <span key={name} style={{
                    display: 'flex', alignItems: 'center', gap: 14, padding: '13px 2px',
                    borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
                  }}>
                    <span style={{ display: 'inline-flex', flex: '0 0 auto', color: 'var(--text-muted)' }}>{prototypeWindow.lineIcon(ic, 15)}</span>
                    <span style={{ width: 138, font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{name}</span>
                    <span style={{ flex: 1, minWidth: 0, display: 'flex', alignItems: 'center' }}>
                      <span style={{ flex: 1, display: 'flex', justifyContent: 'flex-end' }}>
                        {v < 0 ? <span style={{ width: w + '%', height: 9, background: 'var(--money-out)', opacity: .85 }} /> : null}
                      </span>
                      <span style={{ width: 1, height: 15, background: 'var(--line-strong)' }} />
                      <span style={{ flex: 1 }}>
                        {v > 0 ? <span style={{ display: 'block', width: w + '%', height: 9, background: 'var(--money-in)', opacity: .85 }} /> : null}
                      </span>
                    </span>
                    <span style={{
                      width: 112, textAlign: 'right', font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)',
                      fontVariantNumeric: 'tabular-nums', color: v > 0 ? 'var(--money-in)' : 'var(--money-out)'
                    }}>{won(v)}</span>
                    <span style={{ width: 230, textAlign: 'right', font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span>
                  </span>
                );
              })}
              <span style={{ borderTop: '1px solid var(--line)' }} />
            </div>
          </div>
        </div>

        {/* 근거 · 액션 */}
        <div style={{ display: 'flex', alignItems: 'flex-end', gap: 24, paddingTop: 4 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
            <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-muted)', letterSpacing: '.04em' }}>계산에 쓴 값</span>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.7 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
              내 가게 1년치 거래 3,182건에서 뽑은 반복 흐름 · 고른 카드 {CARDS.length}장의 금액과 기간 · {type} 기준 · {GOAL}(평균 {FLOOR.toLocaleString()}만원).
              손님의 마음이나 옆 가게의 대응은 넣지 않았어요.
            </span>
          </span>
          <span style={{ flex: '0 0 auto', display: 'flex', gap: 10 }}>
            <Button variant="secondary" size="lg" icon="‹" onClick={onEdit}>배치 다시 하기</Button>
            <Button variant="primary" size="lg" trailing="›" onClick={onSave}>이 계획을 목표로 저장</Button>
          </span>
        </div>
      </div>
    );
  };

  prototypeWindow.ResultScreen = function ResultScreen({ onDetail, onEdit, onSave }) {
    const d = prototypeWindow.LF_DATA;
    return (
      <Panel style={{ flex: 1, minWidth: 0 }}
        icon={<span style={{ fontSize: 17 }}>🏆</span>}
        title="시뮬레이션 결과" subtitle="선택한 계획과 기준안을 비교한 결과입니다.">
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 12 }}>
            <StatCard icon={<span>🪙</span>} label="기준안 가장 적은 잔액" value="-840,000원" tone="down"
              badge={<Badge tone="danger">위험</Badge>} caption="예상 부족한 돈" />
            <StatCard icon={<span>📋</span>} label="내 계획 가장 적은 잔액" value="+620,000원" tone="up"
              badge={<Badge tone="success">개선 ↑</Badge>} caption="기준안 대비 +1,460,000원 개선" />
            <StatCard icon={<span>📆</span>} label="부족한 돈 발생 시점" value="2월"
              badge={<Badge tone="success" size="sm">3개월 지연 ↑</Badge>} caption="지금 그대로: 11월 → 내 계획: 2월" />
            <StatCard icon={<span>🛡</span>} label="남는 돈" value="+620,000원" tone="up"
              badge={<Badge tone="success">안전</Badge>} caption="가장 적은 잔액이 0보다 큰 금액" />
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '300px 1fr', gap: 12, alignItems: 'start' }}>
            <Panel icon={<span>💡</span>} title="핵심 인사이트" style={{ boxShadow: 'none' }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
                {d.insights.map((i, k) => <InsightItem key={k} tone={i.tone} icon={i.icon}>{i.text}</InsightItem>)}
              </div>
            </Panel>
            <Panel title="월별 현금 흐름 비교" style={{ boxShadow: 'none' }}
              actions={<Button variant="secondary" size="sm" icon="✏️" onClick={onEdit}>시나리오 수정</Button>}>
              <LineChart height={230} unit="원" labels={d.months}
                series={[{ name: '기준안', color: 'var(--blue-500)', values: d.baseline },
                         { name: '내 계획', color: 'var(--decision-dot)', values: d.plan }]} />
            </Panel>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Button variant="secondary" size="lg" trailing="›" full onClick={onDetail} icon="📊">세부 비교 보기</Button>
            <Button variant="primary" size="lg" full onClick={onSave} icon="✨">이 미래 살리기</Button>
          </div>
          <span style={{ textAlign: 'center', font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
            이 미래 살리기를 누르면 이 계획이 대시보드에 반영돼요.
          </span>
        </div>
      </Panel>
    );
  };

  prototypeWindow.DetailScreen = function DetailScreen({ onBack, onEdit, onSave }) {
    const d = prototypeWindow.LF_DATA;
    return (
      <Panel style={{ flex: 1, minWidth: 0 }}
        title="결과 상세 비교"
        actions={<>
          <Button variant="ghost" size="sm" icon="←" onClick={onBack}>결과로 돌아가기</Button>
          <Button variant="primary" size="lg" icon="✨" onClick={onSave}>이 미래 살리기</Button>
        </>}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <div style={{ display: 'grid', gridTemplateColumns: '1.55fr 1fr', gap: 12, alignItems: 'start' }}>
            <Panel title="월별 재무 비교" subtitle="지금 그대로(현재 계획을 유지했을 때)과 내 계획의 현금 잔액을 비교해보세요."
              style={{ boxShadow: 'none' }}
              >
              <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>(단위: 만원)</span>
              <LineChart height={210} unit="" labels={d.months}
                series={[{ name: '지금 그대로', color: 'var(--blue-500)', values: d.baselineM },
                         { name: '내 계획', color: 'var(--decision-dot)', values: d.planM }]} />
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 10, marginTop: 10 }}>
                <MiniStat label="연말 현금 잔액" note="(12월 기준)" a={['지금 그대로', '-1,120만원', 'down']} b={['내 계획', '+620만원', 'up']} c={['차이', '+1,740만원', 'up']} />
                <MiniStat label="연간 최저 현금 잔액" a={['지금 그대로', '-1,120만원', 'down']} b={['내 계획', '+50만원', 'up']} />
                <MiniStat label="부족한 돈 발생 월" a={['지금 그대로', '3월', 'down']} b={['내 계획', '없음', 'up']} />
                <MiniStat label="연간 총 개선 효과 ⓘ" a={['', '+1,740만원', 'up']} />
              </div>
            </Panel>
            <Panel title="차이가 큰 구간" subtitle="지금 그대로 대비 내 계획의 차이가 큰 상위 구간입니다." style={{ boxShadow: 'none' }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
                {d.gaps.map(g => (
                  <div key={g.month} style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '8px 10px', border: '1px solid var(--line-soft)', borderRadius: 'var(--radius-md)' }}>
                    <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)', color: 'var(--text-body)', width: 34 }}>{g.month}</span>
                    <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1 var(--font-num)', color: 'var(--money-in)', width: 96 }}>{g.delta}</span>
                    {prototypeWindow.pxIcon(g.icon)}
                    <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-body)' }}>
                      {g.label}<br /><span style={{ color: 'var(--text-muted)' }}>{g.note}</span>
                    </span>
                  </div>
                ))}
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>ⓘ 차이는 (내 계획 − 지금 그대로) 값입니다.</span>
              </div>
            </Panel>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1.2fr', gap: 12, alignItems: 'start' }}>
            <Panel title="가정값 한눈에 보기" subtitle="이번 시뮬레이션에서 사용된 주요 가정값입니다." pad={false}
              style={{ boxShadow: 'none' }} actions={<Button variant="secondary" size="sm" icon="✏️">가정값 수정</Button>}>
              <DataTable
                columns={[{ key: 'item', label: '항목' }, { key: 'value', label: '값', align: 'right', strong: true },
                          { key: 'src', label: '출처' }, { key: 'note', label: '비고' }]}
                rows={d.assumptions} />
            </Panel>
            <Panel title="주요 결정 타임라인" subtitle="이번 계획에서 적용된 주요 결정과 시점을 확인하세요." style={{ boxShadow: 'none' }}>
              <div style={{ position: 'relative', paddingTop: 18 }}>
                <div style={{ position: 'absolute', top: 8, left: 0, right: 0, height: 2, background: 'var(--line)' }} />
                <div style={{ display: 'flex', gap: 8, overflowX: 'auto', paddingBottom: 4 }}>
                  {Object.values(d.cards).map(c => (
                    <GameCard key={c.id} category={c.category} label={c.timelineLabel} amount={c.amount} icon={prototypeWindow.pxIcon(c.icon)} style={{ flex: '0 0 auto' }} />
                  ))}
                </div>
                <span style={{ display: 'block', marginTop: 10, font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>
                  💡 각 결정 카드를 클릭하면 해당 월의 상세 타임라인으로 이동할 수 있어요.
                </span>
              </div>
            </Panel>
          </div>
        </div>
      </Panel>
    );
  };

  function MiniStat({ label, note, a, b, c }) {
    const row = ([k, v, tone]) => v ? (
      <div key={k + v} style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
        <span style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
        <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.2 var(--font-num)', color: tone === 'down' ? 'var(--money-out)' : 'var(--money-in)' }}>{v}</span>
      </div>
    ) : null;
    return (
      <div style={{ border: '1px solid var(--line)', borderRadius: 'var(--radius-md)', padding: '9px 10px', background: 'var(--white)' }}>
        <div style={{ font: 'var(--fw-bold) var(--fs-xs)/1.3 var(--font-ui)', color: 'var(--text-title)', marginBottom: 6 }}>
          {label} {note ? <span style={{ color: 'var(--text-muted)', fontWeight: 400 }}>{note}</span> : null}
        </div>
        {[a, b, c].filter(Boolean).map(row)}
      </div>
    );
  }

  /* 시나리오 편집 중 다른 메뉴로 나가려 할 때 */
  prototypeWindow.LeaveGuardModal = function LeaveGuardModal({ onDraft, onDiscard, onClose, name = 'B안' }) {
    const { Modal, Button } = prototypeWindow.DS;
    return (
      <Modal width={460} title="아직 저장하지 않았어요" onClose={onClose}
        footer={<>
          <Button variant="secondary" onClick={onDiscard}>무시하기</Button>
          <Button variant="primary" onClick={onDraft}>임시저장하기</Button>
        </>}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <span style={{ font: 'var(--fw-regular) var(--fs-body)/1.75 var(--font-ui)', color: 'var(--text-body)', textWrap: 'pretty' }}>
            지금 나가면 편집 중인 카드 배치가 사라져요. 임시저장하면 1년 타임라인에 그대로 남겨두고 나중에 이어서 할 수 있어요.
          </span>
          <span style={{ display: 'flex', flexDirection: 'column', gap: 8, padding: '14px 16px', border: '1px solid var(--line)' }}>
            {[['임시저장할 이름', name], ['배치한 카드', '5장 · 잠근 카드 2장'], ['마지막 변경', '방금 전']].map(([k, v]) => (
              <span key={k} style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
                <span style={{ flex: 1, font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.4 var(--font-ui)', color: 'var(--text-title)' }}>{v}</span>
              </span>
            ))}
          </span>
        </div>
      </Modal>
    );
  };

  prototypeWindow.SaveModal = function SaveModal({ onClose }) {
    const { Modal, Tabs, Input, Select, Button, Badge } = prototypeWindow.DS;
    const d = prototypeWindow.LF_DATA;
    const [tab, setTab] = React.useState('불러오기');
    const [sel, setSel] = React.useState(0);
    return (
      <Modal title="시나리오 저장 / 불러오기" icon={<span>💾</span>} width={860} onClose={onClose}
        toolbar={<Tabs tabs={['저장', '불러오기']} value={tab} onChange={setTab} />}
        footer={<Button variant="secondary" onClick={onClose}>취소</Button>}>
        <div style={{ display: 'grid', gridTemplateColumns: '1.25fr 1fr', gap: 14 }}>
          <div>
            <div style={{ display: 'flex', gap: 8, marginBottom: 10 }}>
              <Input size="sm" icon="⌕" placeholder="시나리오 이름을 검색하세요" wrapStyle={{ flex: 1 }} />
              <Select size="sm" options={['최근 수정 순', '이름 순', '가장 적은 잔액 순']} />
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
              {d.scenarios.map((s, i) => (
                <div key={s.name} onClick={() => setSel(i)} style={{
                  display: 'flex', alignItems: 'center', gap: 10, padding: '10px 11px', cursor: 'pointer',
                  borderRadius: 'var(--radius-md)', background: sel === i ? 'var(--blue-50)' : 'var(--white)',
                  border: '1px solid ' + (sel === i ? 'var(--blue-200)' : 'var(--line)')
                }}>
                  <span style={{ fontSize: 18 }}>{s.emoji}</span>
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{s.name}</div>
                    <div style={{ font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{s.date}</div>
                  </div>
                  <Badge tone="accent" size="sm">{s.type}</Badge>
                  <Badge tone={s.state === '안전' ? 'success' : 'warn'} size="sm">{s.state}</Badge>
                  <Button size="sm">불러오기</Button>
                  <Button size="sm" variant="secondary">이름 변경</Button>
                </div>
              ))}
            </div>
          </div>
          <div style={{ border: '1px solid var(--line)', borderRadius: 'var(--radius-md)', padding: 12 }}>
            <div style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)', marginBottom: 8 }}>선택한 시나리오 미리보기</div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 10 }}>
              <span style={{ fontSize: 18 }}>{d.scenarios[sel].emoji}</span>
              <div>
                <div style={{ font: 'var(--fw-bold) var(--fs-h4)/1.2 var(--font-ui)', color: 'var(--text-title)' }}>{d.scenarios[sel].name}</div>
                <div style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>마지막 수정일 {d.scenarios[sel].date}</div>
              </div>
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(6, 1fr)', gap: 2, marginBottom: 10 }}>
              {d.months.slice(0, 6).map(m => (
                <div key={m} style={{ font: 'var(--fw-bold) 9px/1 var(--font-ui)', color: 'var(--text-muted)', textAlign: 'center', padding: '4px 0', background: 'var(--ivory-100)', borderRadius: 4 }}>{m}</div>
              ))}
            </div>
            <div style={{ display: 'flex', flexWrap: 'wrap', gap: 5, marginBottom: 12 }}>
              {['hire', 'machine', 'ads', 'revenue', 'settlement', 'loan'].map(id => {
                const c = d.cards[id];
                return <GameCard key={id} variant="chip" category={c.category} label={c.label} icon={prototypeWindow.pxIcon(c.icon, 12)} style={{ transform: 'scale(.9)', transformOrigin: 'left center' }} />;
              })}
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8, borderTop: '1px solid var(--line-soft)', paddingTop: 10 }}>
              {[['🗂 카드 수', '7개'], ['🔒 고정 카드 수', '3개'], ['🪙 예상 가장 적은 잔액', '10,160,000원']].map(([k, v]) => (
                <div key={k}>
                  <div style={{ font: 'var(--fw-regular) 10px/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</div>
                  <div style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-num)', color: 'var(--text-title)' }}>{v}</div>
                </div>
              ))}
            </div>
            <div style={{ marginTop: 10, font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>💡 시나리오를 불러오면 현재 구성은 덮어써지게 됩니다.</div>
          </div>
        </div>
      </Modal>
    );
  };

})();

