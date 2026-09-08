// @ts-nocheck -- mechanically preserved v7 screen behavior; typed at the app boundary.
/* eslint-disable */
import React from 'react'
import { A, DS, prototypeWindow } from '@/shared/lib/prototype-runtime'
const LFASSET = A;
(function () {
  const { Panel, Button, Badge, StatCard, LineChart, InsightItem, TipBox, Input, IconButton, Tabs } = prototypeWindow.DS;
  const A = n => LFASSET(n);

  prototypeWindow.FlowCard = function FlowCard({ tone = 'neutral', icon, label, value, items, note, style }) {
    const T = {
      neutral: ['var(--cream-200)', 'var(--warn-line)', 'var(--text-title)'],
      in: ['var(--decision-bg)', 'var(--decision-line)', 'var(--money-in)'],
      out: ['var(--danger-bg)', 'var(--danger-line)', 'var(--money-out)'],
      info: ['var(--blue-50)', 'var(--blue-200)', 'var(--blue-600)']
    }[tone];
    return (
      <div style={{
        background: T[0], border: '1px solid ' + T[1], borderRadius: 'var(--radius-lg)', padding: '15px 14px',
        display: 'flex', flexDirection: 'column', gap: 10, minWidth: 0, ...style
      }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
          <span style={{
            width: 26, height: 26, flex: '0 0 auto', borderRadius: 'var(--radius-pill)', background: 'var(--white)',
            border: '1px solid ' + T[1], display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: 14
          }}>{icon}</span>
          <span style={{ font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)', color: T[2], minWidth: 0 }}>{label}</span>
        </div>
        <span style={{ font: 'var(--fw-bold) 22px/1.2 var(--font-num)', color: T[2], whiteSpace: 'nowrap', letterSpacing: '-.01em', fontVariantNumeric: 'tabular-nums' }}>{value}</span>
        {items ? (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
            {items.map(i => (
              <div key={i.label} style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-body)' }}>· {i.label}</span>
                <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1.4 var(--font-num)', color: 'var(--text-body)', whiteSpace: 'nowrap' }}>{i.amount}</span>
              </div>
            ))}
          </div>
        ) : null}
        {note ? (
          <span style={{ marginTop: 'auto', paddingTop: 6, borderTop: '1px solid ' + T[1], font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span>
        ) : null}
      </div>
    );
  };

  prototypeWindow.FlowChart = function FlowChart({ labels, inflow, outflow, cum, height = 300 }) {
    const W = 1000, H = 300, L = 78, R = 18, T = 22, B = 40;
    const top = 14, bottom = -4;
    const y = v => T + (top - v) / (top - bottom) * (H - T - B);
    const n = labels.length;
    const step = (W - L - R) / n;
    const x = i => L + step * (i + 0.5);
    const grid = [14, 12, 8, 4, 0, -4];
    const bw = Math.min(11, step / 3.2);
    return (
      <svg viewBox={'0 0 ' + W + ' ' + H} style={{ width: '100%', height }}>
        {grid.map(g => (
          <g key={g}>
            <line x1={L} x2={W - R} y1={y(g)} y2={y(g)} stroke={g === 0 ? 'var(--line)' : 'var(--line-soft)'} strokeDasharray={g === 0 ? '' : '3 4'} />
            <text x={L - 8} y={y(g) + 4} textAnchor="end" style={{ font: 'var(--fw-regular) 10px var(--font-num)', fill: 'var(--text-muted)' }}>
              {g === 0 ? '0' : (g * 1000000).toLocaleString()}
            </text>
          </g>
        ))}
        {labels.map((l, i) => (
          <g key={l}>
            <rect x={x(i) - bw - 1} y={y(inflow[i])} width={bw} height={Math.max(2, y(0) - y(inflow[i]))} rx="2" fill="#7CC49A" />
            <rect x={x(i) + 1} y={y(0)} width={bw} height={Math.max(2, y(outflow[i]) - y(0))} rx="2" fill="#F19B95" />
            <text x={x(i) - bw / 2 - 1} y={y(inflow[i]) - 5} textAnchor="middle" style={{ font: 'var(--fw-bold) 9px var(--font-num)', fill: 'var(--text-body)' }}>{inflow[i].toFixed(1)}M</text>
            <text x={x(i) + bw / 2 + 1} y={y(outflow[i]) + 12} textAnchor="middle" style={{ font: 'var(--fw-bold) 9px var(--font-num)', fill: 'var(--money-out)' }}>{outflow[i].toFixed(1)}M</text>
            <text x={x(i)} y={H - 14} textAnchor="middle" style={{ font: 'var(--fw-regular) 9.5px var(--font-ui)', fill: 'var(--text-muted)' }}>{l}</text>
          </g>
        ))}
        <polyline fill="none" stroke="var(--blue-500)" strokeWidth="3" points={cum.map((v, i) => x(i) + ',' + y(v)).join(' ')} />
        {cum.map((v, i) => (
          <g key={i}>
            <circle cx={x(i)} cy={y(v)} r="3.2" fill="var(--white)" stroke="var(--blue-500)" strokeWidth="2" />
            <text x={x(i)} y={y(v) - 10} textAnchor="middle" style={{ font: 'var(--fw-bold) 11px var(--font-num)', fill: 'var(--blue-600)' }}>{v.toFixed(1)}M</text>
          </g>
        ))}
      </svg>
    );
  };

  function DonutBlock({ tone, title, total, parts }) {
    const color = tone === 'in' ? 'var(--money-in)' : 'var(--money-out)';
    const bg = tone === 'in' ? 'var(--decision-bg)' : 'var(--danger-bg)';
    const line = tone === 'in' ? 'var(--decision-line)' : 'var(--danger-line)';
    return (
      <div style={{ background: bg, border: '1px solid ' + line, borderRadius: 'var(--radius-lg)', padding: '14px 15px', display: 'flex', flexDirection: 'column', gap: 12 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
          <span style={{
            width: 28, height: 28, borderRadius: 'var(--radius-pill)', background: 'var(--white)', border: '1px solid ' + line,
            display: 'flex', alignItems: 'center', justifyContent: 'center', fontSize: 13
          }}>{tone === 'in' ? '↓' : '↑'}</span>
          <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.4 var(--font-ui)', color }}>
            {title}<br /><span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-num)', color: 'var(--text-title)' }}>합계 {total}</span>
          </span>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
          <prototypeWindow.Donut parts={parts} size={132} thickness={24} center={total.replace('+', '').replace('-', '')} sub={tone === 'in' ? '' : '(지출)'} centerColor={color} />
          <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 9 }}>
            {parts.map(p => (
              <div key={p.label} style={{ display: 'flex', alignItems: 'flex-start', gap: 8 }}>
                <span style={{ width: 9, height: 9, borderRadius: 3, background: p.color, marginTop: 4, flex: '0 0 auto' }} />
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-body)' }}>
                  {p.label}<br />
                  <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.4 var(--font-num)', color: 'var(--text-title)' }}>{p.amount}</span>
                  <span style={{ color: 'var(--text-muted)' }}> ({p.pct}%)</span>
                </span>
              </div>
            ))}
          </div>
        </div>
      </div>
    );
  }

  /* 이번 달 거래 내역 — 진단 요약에서 ‘자세히 보기’로 들어옵니다 */
  prototypeWindow.MonthDetail = function MonthDetail({ onBack, onClassify, onGoTab }) {
    const [tab, setTab] = React.useState('전체');
    const [page, setPage] = React.useState(1);
    const PER = 8;
    const goTab = t => { setTab(t); setPage(1); };
    const ROWS = [
      ['08.27', '카드 매출 입금', '신한카드 정산', '+412,000원', '카드 매출'],
      ['08.27', '현금 매출', '현금 주문 14건', '+96,000원', '현금 매출'],
      ['08.27', '배달앱 정산 입금', '배달의민족 정산', '+412,000원', '배달앱 정산'],
      ['08.26', '식자재 대금', '커피원두 도매', '-480,000원', '식자재'],
      ['08.26', '카드 매출 입금', '삼성카드 정산', '+318,500원', '카드 매출'],
      ['08.25', '직원 급여', '박OO 급여', '-1,450,000원', '인건비'],
      ['08.25', '직원 급여', '이OO 급여', '-1,050,000원', '인건비'],
      ['08.25', '대출 원리금', '운영자금 대출 상환', '-450,000원', '대출상환'],
      ['08.25', '카드 매출 입금', 'KB카드 정산', '+287,000원', '카드 매출'],
      ['08.23', '식자재 대금', '유제품 납품', '-215,000원', '식자재'],
      ['08.20', '배달앱 정산 입금', '배달의민족 정산', '+388,000원', '배달앱 정산'],
      ['08.19', '식자재 대금', '커피원두 도매', '-460,000원', '식자재'],
      ['08.17', '현금 매출', '단체 주문 1건 포함', '+2,180,000원', '현금 매출'],
      ['08.15', '공과금', '한국전력 요금', '-242,000원', '공과금'],
      ['08.15', '공과금', '상하수도 요금', '-64,000원', '공과금'],
      ['08.15', '공과금', '도시가스 요금', '-71,000원', '공과금'],
      ['08.13', '배달앱 정산 입금', '쿠팡이츠 정산', '+204,000원', '배달앱 정산'],
      ['08.10', '확인 필요', '김철수 출금', '-800,000원', null],
      ['08.01', '임대료', '망원빌딩 자동이체', '-1,800,000원', '임대료']
    ];
    const all = tab === '전체' ? ROWS
      : tab === '들어온 돈' ? ROWS.filter(r => r[3].startsWith('+'))
      : ROWS.filter(r => r[3].startsWith('-'));
    const pages = Math.max(1, Math.ceil(all.length / PER));
    const cur = Math.min(page, pages);
    const list = all.slice((cur - 1) * PER, cur * PER);

    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 26 }}>
        <div style={{ display: 'flex', gap: 30, marginBottom: -4 }}>
          {['요약 리포트', '돈 흐름', '평소와 다른 점'].map(t => {
            const n = t === '평소와 다른 점' ? 4 : 0;
            const on = t === '돈 흐름';
            return (
              <button type="button" key={t} onClick={() => onGoTab && onGoTab(t)} style={{
                all: 'unset', cursor: 'pointer', position: 'relative',
                display: 'flex', alignItems: 'center', gap: 6, padding: '0 0 12px',
                font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)',
                color: on ? 'var(--brand)' : 'var(--text-muted)',
                transition: 'color .22s ease'
              }}>
                {t}
                {n ? <span style={{
                  minWidth: 17, height: 17, padding: '0 5px', boxSizing: 'border-box', borderRadius: 9,
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  background: 'var(--ivory-100)', color: 'var(--text-muted)', font: 'var(--fw-bold) 10px/1 var(--font-num)'
                }}>{n}</span> : null}
                <span style={{
                  position: 'absolute', left: 0, right: 0, bottom: 0, height: 2,
                  background: 'var(--brand)', transformOrigin: 'left center',
                  transform: on ? 'scaleX(1)' : 'scaleX(0)',
                  opacity: on ? 1 : 0,
                  transition: 'transform .32s cubic-bezier(.2,.8,.2,1), opacity .24s ease'
                }} />
              </button>
            );
          })}
        </div>

        <div style={{ display: 'flex', alignItems: 'flex-end', gap: 14 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 16, alignItems: 'flex-start' }}>
            <button type="button" onClick={onBack} style={{
              all: 'unset', cursor: 'pointer', display: 'inline-flex', alignItems: 'center', gap: 8,
              font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
            }}>
              <span style={{
                width: 30, height: 30, borderRadius: 15, display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                border: '1px solid var(--line-strong)', color: 'var(--text-title)', font: 'var(--fw-bold) 13px/1 var(--font-ui)'
              }}>‹</span>
              돌아가기
            </button>
            <span style={{ font: '700 24px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>이번 달 거래 내역</span>
          </span>
        </div>

        <div style={{ display: 'flex' }}>
          {[
            ['들어온 돈', '15,300,000원', 'var(--money-in)'],
            ['나간 돈', '8,330,000원', 'var(--money-out)'],
            ['남은 돈', '6,970,000원', 'var(--text-title)'],
            ['거래 건수', ROWS.length + '건', 'var(--text-title)']
          ].map(([k, v, c], idx) => (
            <span key={k} style={{
              flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6,
              paddingLeft: idx ? 26 : 0, marginLeft: idx ? 26 : 0,
              borderLeft: idx ? '1px solid var(--line-soft)' : 'none'
            }}>
              <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
              <span style={{ font: '700 22px/1.2 var(--font-num)', color: c, fontVariantNumeric: 'tabular-nums' }}>{v}</span>
            </span>
          ))}
        </div>

        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <span style={{ display: 'flex', justifyContent: 'flex-end', gap: 8, padding: '18px 2px 20px' }}>
            {['전체', '들어온 돈', '나간 돈'].map(t => {
              const on = tab === t;
              return (
                <button type="button" key={t} onClick={() => goTab(t)} style={{
                  all: 'unset', cursor: 'pointer', padding: '8px 16px', borderRadius: 'var(--radius-pill)',
                  font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)',
                  background: on ? 'var(--ink-900)' : 'transparent',
                  border: '1px solid ' + (on ? 'var(--ink-900)' : 'var(--line-strong)'),
                  color: on ? 'var(--white)' : 'var(--text-body)'
                }}>{t}</button>
              );
            })}
          </span>
          <span style={{
            display: 'flex', alignItems: 'center', gap: 14, padding: '0 2px 9px',
            font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)'
          }}>
            <span style={{ width: 44 }}>날짜</span>
            <span style={{ flex: 1 }}>내역</span>
            <span style={{ width: 96 }}>분류</span>
            <span style={{ width: 104, textAlign: 'right' }}>금액</span>
            <span style={{ width: 34 }} />
          </span>
          {list.map(([date, cat, name, amt, tag], k) => (
            <span key={date + name + k} style={{
              display: 'flex', alignItems: 'center', gap: 14, padding: '13px 2px',
              borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
            }}>
              <span style={{ width: 44, font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-num)', color: 'var(--text-muted)' }}>{date}</span>
              <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 2 }}>
                <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{name}</span>
                <span style={{ font: 'var(--fw-regular) 11px/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{cat}</span>
              </span>
              <span style={{ width: 96 }}>
                {tag ? (
                  <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-body)' }}>{tag}</span>
                ) : (
                  <span style={{
                    padding: '3px 7px', border: '1px solid var(--brand)',
                    font: 'var(--fw-bold) 10px/1.4 var(--font-ui)', color: 'var(--brand)'
                  }}>분류 필요</span>
                )}
              </span>
              <span style={{
                width: 104, textAlign: 'right', whiteSpace: 'nowrap',
                font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                color: amt.startsWith('+') ? 'var(--money-in)' : 'var(--text-title)'
              }}>{amt}</span>
              <span style={{ width: 34, textAlign: 'right' }}>
                <button type="button" onClick={() => onClassify && onClassify({ merchant: name, sub: cat, recent: amt, recentWhen: date })} style={{
                  all: 'unset', cursor: 'pointer', font: 'var(--fw-regular) 11px/1 var(--font-ui)',
                  color: 'var(--text-muted)', textDecoration: 'underline'
                }}>수정</button>
              </span>
            </span>
          ))}
          <span style={{ borderTop: '1px solid var(--line)' }} />

          <span style={{ display: 'flex', alignItems: 'center', gap: 12, paddingTop: 18 }}>
            <span style={{ flex: 1, font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
              전체 {all.length}건 중 {(cur - 1) * PER + 1}–{Math.min(cur * PER, all.length)}건
            </span>
            <span style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
              <button type="button" onClick={() => setPage(Math.max(1, cur - 1))} style={{
                all: 'unset', cursor: cur === 1 ? 'default' : 'pointer',
                width: 28, height: 28, boxSizing: 'border-box', display: 'inline-flex',
                alignItems: 'center', justifyContent: 'center', border: '1px solid var(--line)',
                font: 'var(--fw-bold) 12px/1 var(--font-ui)',
                color: cur === 1 ? 'var(--ink-300)' : 'var(--text-title)'
              }}>‹</button>
              {Array.from({ length: pages }, (_, k) => k + 1).map(n => (
                <button type="button" key={n} onClick={() => setPage(n)} style={{
                  all: 'unset', cursor: 'pointer',
                  width: 28, height: 28, boxSizing: 'border-box', display: 'inline-flex',
                  alignItems: 'center', justifyContent: 'center',
                  background: n === cur ? 'var(--ink-900)' : 'transparent',
                  border: '1px solid ' + (n === cur ? 'var(--ink-900)' : 'var(--line)'),
                  color: n === cur ? 'var(--white)' : 'var(--text-muted)',
                  font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-num)'
                }}>{n}</button>
              ))}
              <button type="button" onClick={() => setPage(Math.min(pages, cur + 1))} style={{
                all: 'unset', cursor: cur === pages ? 'default' : 'pointer',
                width: 28, height: 28, boxSizing: 'border-box', display: 'inline-flex',
                alignItems: 'center', justifyContent: 'center', border: '1px solid var(--line)',
                font: 'var(--fw-bold) 12px/1 var(--font-ui)',
                color: cur === pages ? 'var(--ink-300)' : 'var(--text-title)'
              }}>›</button>
            </span>
          </span>
        </div>
      </div>
    );
  };

  /* 30일 잔액 곡선 계산 방식 — 개발 설명용 */
  prototypeWindow.ForecastHowto = function ForecastHowto({ onClose }) {
    const H = ({ children }) => (
      <span style={{ font: 'var(--fw-bold) var(--fs-body)/1.4 var(--font-ui)', color: 'var(--text-title)', paddingTop: 6 }}>{children}</span>
    );
    const P = ({ children }) => (
      <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.8 var(--font-ui)', color: 'var(--text-body)', textWrap: 'pretty' }}>{children}</span>
    );
    const Item = ({ k, children }) => (
      <span style={{ display: 'flex', gap: 10, padding: '9px 0', borderTop: '1px solid var(--line-soft)' }}>
        <span style={{ width: 92, flex: '0 0 auto', font: 'var(--fw-bold) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-title)' }}>{k}</span>
        <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-regular) var(--fs-sm)/1.7 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>{children}</span>
      </span>
    );
    return (
      <DS.Modal width={720} title="30일 잔액 곡선은 어떻게 계산하나요" onClose={onClose}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12, maxHeight: 560, overflow: 'auto', paddingRight: 4 }}>
          <P>오늘 잔액 + 앞으로 들어올 돈 − 앞으로 나갈 돈을 날짜별로 누적한 값입니다. 세 종류의 돈을 각각 다른 방법으로 구합니다.</P>

          <H>1. 확정된 돈 — 계산이 아니라 조회</H>
          <P>이미 벌어진 일이라 예측이 필요 없습니다.</P>
          <span style={{ display: 'flex', flexDirection: 'column' }}>
            <Item k="오늘 잔액">계좌 API의 잔액 조회.</Item>
            <Item k="들어올 정산금">POS 결제 내역 중 아직 계좌에 입금되지 않은 건. 카드사별 정산 주기(신한 2영업일, 배민 주 1회 등)를 표로 갖고 있으면 입금일이 나옵니다. 화면의 418만원이 이것입니다.</Item>
            <Item k="나갈 고정비">계좌 거래내역에서 이미 찾아둔 반복 항목. 임대료 매월 1일, 급여 25일처럼 날짜와 금액이 정해져 있습니다.</Item>
          </span>
          <P>30일 곡선의 굴곡 대부분이 이 두 가지에서 나옵니다. 머신러닝이 전혀 필요 없는 부분이고, 정확도도 높습니다.</P>

          <H>2. 예측이 필요한 돈 — 앞으로의 매출</H>
          <P>이것만 진짜 예측입니다. 방법은 단순한 순서로 세 가지입니다.</P>
          <P>가장 단순한 방법은 <b>요일별 평균</b>입니다. 지난 8주치 월요일 매출을 평균 내서 다음 월요일에 넣습니다. 카페처럼 요일 패턴이 강한 업종에서는 이것만으로도 꽤 맞습니다. 여기에 월별 계수를 곱하면(12월 1.18배, 1월 0.85배 같은) 계절성까지 들어갑니다. 구현은 SQL 집계 몇 줄입니다.</P>
          <P>다음 단계는 <b>이동평균 + 추세</b>입니다. 최근 4주가 그 이전 8주보다 계속 높으면 상승 추세로 보고 기울기를 반영합니다.</P>
          <P>더 정교하게 가려면 <b>Prophet이나 SARIMA</b> 같은 시계열 모델을 씁니다. 다만 소상공인 1년치 데이터(365일)로는 계절성을 한 번밖에 못 봐서, 요일별 평균 대비 이득이 크지 않습니다. 초기에는 요일별 평균으로 시작하고, 데이터가 2년 쌓이면 모델을 바꾸는 게 현실적입니다.</P>

          <H>3. 지키고 싶은 300만원 선</H>
          <P>사용자가 온보딩에서 입력한 값입니다. 계산이 아니라 설정값입니다.</P>

          <H>계산 순서</H>
          <pre style={{
            margin: 0, padding: '16px 18px', background: 'var(--ivory-100)', overflow: 'auto', flex: '0 0 auto',
            font: "var(--fw-regular) 12px/1.8 var(--font-num)", color: 'var(--text-title)'
          }}>{'잔액[0] = 오늘 잔액\nfor 날짜 d in 1..30:\n    잔액[d] = 잔액[d-1]\n            + 정산예정[d]        (확정)\n            + 예상매출[d]        (예측)\n            - 고정비[d]          (확정)\n            - 예상변동비[d]      (매출 × 원가율)'}</pre>
          <P>식자재비는 매출에 비례하니 예상 매출에 원가율(과거 1년 평균)을 곱해서 뺍니다.</P>

          <H>서버 구조</H>
          <P>매일 새벽 배치로 전 사용자의 30일 곡선을 미리 계산해 저장해두면, 사장님이 화면을 열 때는 조회만 하면 됩니다. 하루 중 새 거래가 들어오면 그 부분만 갱신합니다. 사용자당 30개 행이라 저장 부담은 없습니다.</P>

          <H>주의할 점 셋</H>
          <span style={{ display: 'flex', flexDirection: 'column' }}>
            <Item k="예측 구간">지금은 선 하나만 있는데, 실제로는 “9월 25일 잔액 690만원”이 아니라 “500만~880만원 사이”입니다. 회색 띠로 범위를 깔면 정직합니다.</Item>
            <Item k="확정과 예측">앞쪽 열흘은 정산 입금이 확정돼 있어 거의 정확하고, 뒤쪽 스무날은 매출 예측이 섞여 흐릿합니다. 선을 앞은 실선, 뒤는 점선으로 하는 방법이 있습니다.</Item>
            <Item k="데이터 부족">3개월 미만이면 요일 평균이 불안정합니다. 이 경우 곡선 대신 “아직 예측하기엔 자료가 부족해요”를 보여주는 게 맞습니다.</Item>
          </span>
        </div>
      </DS.Modal>
    );
  };

  prototypeWindow.FirstDashboard = function FirstDashboard({ onCreate, onDetail, tab: forced }) {
    const MONTHS = ['9월', '10월', '11월', '12월', '1월', '2월', '3월', '4월', '5월', '6월', '7월', '8월'];
    const SALES = prototypeWindow.SALES_M;
    const maxS = Math.max(...SALES);
    const avgS = SALES.reduce((a, b) => a + b, 0) / SALES.length;
    const peakK = SALES.indexOf(Math.max(...SALES));
    /* 달마다 저장된 실적 — 그래프를 누르면 돈 흐름 탭에서 이 값을 봅니다 */
    const SPEND = [820, 866, 940, 1010, 798, 774, 812, 866, 903, 962, 946, 1030];
    const [focusM, setFocusM] = React.useState(11);
    /* 고른 달에 맞춰 아래 내용도 함께 바뀝니다 */
    const NOW_M = 11;
    const isNow = focusM === NOW_M;
    const mName = MONTHS[focusM];
    const mNum = parseInt(mName, 10);
    const mScale = SPEND[focusM] / SPEND[NOW_M];
    const scaleWon = v => Math.round(v * mScale / 10000) * 10000;
    const wonStr = v => v.toLocaleString() + '원';
    const outRows = [
      [mNum + '.15', '공과금', '전기·수도·가스', scaleWon(377000), '13일 뒤'],
      [mNum + '.25', '직원 급여', '박OO · 이OO', scaleWon(2500000), '23일 뒤'],
      [mNum + '.25', '대출 원리금', '운영자금 대출', scaleWon(450000), '23일 뒤'],
      [(isNow ? (mNum % 12 + 1) : mNum) + '.1', '임대료', '망원빌딩', scaleWon(1800000), '29일 뒤']
    ];
    const outSum = outRows.reduce((a2, r2) => a2 + r2[3], 0);
    const inRows = [
      [mNum + '.27', '배달의민족', '주간 정산', scaleWon(1680000), null],
      [mNum + '.28', '신한카드', '카드 매출 정산', scaleWon(1240000), null],
      [mNum + '.27', '삼성카드', '카드 매출 정산', scaleWon(862000), null],
      [isNow ? '미정' : mNum + '.30', 'KB카드', '카드 매출 정산', scaleWon(400000), isNow ? '2일 늦어요' : null]
    ];
    const inSum = inRows.reduce((a2, r2) => a2 + r2[3], 0);
    const costRows = [['식자재', 3200000, '+13%'], ['인건비', 2500000, '0%'], ['임대료', 1800000, '+6%'],
      ['대출상환', 450000, '0%'], ['공과금', 380000, '+9%']].map(c2 => [c2[0], scaleWon(c2[1]), c2[2]]);
    const costSum = costRows.reduce((a2, r2) => a2 + r2[1], 0);
    const lowK = SALES.indexOf(Math.min(...SALES));
    const COST = [
      ['식자재', 3200000, 38],
      ['인건비', 2500000, 30],
      ['임대료', 1800000, 22],
      ['대출상환', 450000, 5],
      ['공과금', 380000, 5]
    ];
    const CAL = [
      [1, '임대료', '-180만'],
      [10, '카드 정산', '+310만'],
      [15, '공과금', '-38만'],
      [25, '급여 · 대출', '-295만']
    ];
    const calDays = Object.fromEntries(CAL.map(c => [c[0], c]));

    const MoreLink = ({ label, onClick }) => (
      <button type="button" onClick={onClick} style={{
        all: 'unset', cursor: 'pointer', display: 'inline-flex', alignItems: 'center', gap: 9,
        font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)', color: 'var(--brand)'
      }}>
        {label}
        <span style={{
          width: 30, height: 30, borderRadius: 15, flex: '0 0 auto', boxSizing: 'border-box',
          display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
          background: 'var(--brand)', color: 'var(--white)',
          font: 'var(--fw-bold) 14px/1 var(--font-ui)',
          animation: 'lfNudge 1.8s cubic-bezier(.4,0,.2,1) infinite'
        }}>›</span>
      </button>
    );

    const Section = ({ title, note, right, children }) => (
      <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
        <div style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
            <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{title}</span>
            {note ? <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span> : null}
          </span>
          {right}
        </div>
        {children}
      </div>
    );


    /* POS·계좌에서 뽑은 이상값 — 평소 범위를 벗어난 날 */
    const ANOMALIES = [
      { id: 'a1', dir: 'down', title: '월요일 매출이 평소보다 33만원 적어요', when: '8월 25일', days: '3주째',
        value: 1120000, base: 1450000, band: [1310000, 1590000], pct: -22.8, diff: -330000,
        unit: '주별 월요일 매출', axis: ['12주 전', '6주 전', '이번 주'],
        series: [1490000, 1520000, 1430000, 1460000, 1550000, 1410000, 1480000, 1390000, 1440000, 1210000, 1180000, 1120000],
        outFrom: 9,
        where: '오후 2–5시 · 홀 주문', why: '같은 요일 12주 평균보다 아래 범위를 벗어났어요. 3주 연속이라 일시적인 변동으로 보기 어려워요.',
        impact: '이대로 4주 더 가면 10월 25일 잔액이 84만원 부족해져요.' },
      { id: 'a2', dir: 'up', title: '하루 매출이 평소의 2.4배였어요', when: '8월 17일', days: '하루',
        value: 2180000, base: 906000, band: [720000, 1090000], pct: 140.5, diff: 1274000,
        unit: '일별 매출', axis: ['14일 전', '7일 전', '어제'],
        series: [880000, 940000, 1010000, 860000, 790000, 920000, 970000, 2180000, 890000, 850000, 930000, 1020000, 880000, 910000],
        outFrom: 7, outTo: 7,
        where: '오전 10시 · 단체 주문 1건 (케이터링 210만원)', why: '한 건이 하루 매출을 끌어올렸어요. 이후 열흘은 다시 평소 범위예요.',
        impact: '한 번뿐인 매출로 보고 다음 달 예측에서 뺐어요. 넣으면 매출이 실제보다 높게 잡혀요.' },
      { id: 'a3', dir: 'up', title: '인테리어로 620만원이 한 번에 나갔어요', when: '7월 12일', days: '하루',
        value: 6200000, base: 380000, band: [0, 900000], pct: 1531.6, diff: 5820000,
        unit: '월별 시설·비품 지출', axis: ['12개월 전', '6개월 전', '이번 달'],
        series: [310000, 0, 420000, 180000, 0, 560000, 240000, 0, 390000, 6200000, 120000, 0],
        outFrom: 9, outTo: 9,
        where: '(주)한빛인테리어 · 계좌 출금', why: '지난 1년에 없던 종류의 지출이에요. 매달 반복되는 흐름이 아니에요.',
        impact: '한 번뿐인 지출로 보고 월평균 계산에서 뺐어요.' },
      { id: 'a4', dir: 'up', title: '식자재 비중이 21.3%에서 27.7%로 올랐어요', when: '8월', days: '2개월째',
        value: 3200000, base: 2460000, band: [2280000, 2680000], pct: 30.1, diff: 740000,
        unit: '월별 식자재 지출', axis: ['12개월 전', '6개월 전', '이번 달'],
        series: [2380000, 2450000, 2520000, 2410000, 2600000, 2340000, 2480000, 2550000, 2420000, 2510000, 2940000, 3200000],
        outFrom: 10,
        where: '커피원두 도매 · 주 2회 → 주 3회', why: '매출은 비슷한데 식자재 지출만 늘었어요. 두 달 연속 위 범위를 벗어났어요.',
        impact: '매달 74만원씩 더 나가면 남는 돈이 697만원에서 623만원으로 줄어요.' }
    ];

    const won = n => n.toLocaleString() + '원';
    const [tab, setTab] = React.useState(forced || '요약 리포트');
    const [howto, setHowto] = React.useState(false);
    React.useEffect(() => { if (forced) setTab(forced); }, [forced]);

    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 48 }}>

        {/* 하위 탭 */}
        <div style={{ display: 'flex', gap: 30, marginBottom: -4 }}>
          {['요약 리포트', '돈 흐름', '평소와 다른 점'].map(t => {
            const on = tab === t;
            const n = t === '평소와 다른 점' ? ANOMALIES.length : 0;
            return (
              <button type="button" key={t} onClick={() => setTab(t)} style={{
                all: 'unset', cursor: 'pointer', position: 'relative',
                display: 'flex', alignItems: 'center', gap: 6, padding: '0 0 12px',
                font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)',
                color: on ? 'var(--brand)' : 'var(--text-muted)',
                transition: 'color .22s ease'
              }}>
                {t}
                {n ? <span style={{
                  minWidth: 17, height: 17, padding: '0 5px', boxSizing: 'border-box', borderRadius: 9,
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  background: on ? 'var(--brand)' : 'var(--ivory-100)',
                  color: on ? 'var(--white)' : 'var(--text-muted)', font: 'var(--fw-bold) 10px/1 var(--font-num)',
                  transition: 'background .22s ease, color .22s ease'
                }}>{n}</span> : null}
                <span style={{
                  position: 'absolute', left: 0, right: 0, bottom: 0, height: 2,
                  background: 'var(--brand)', transformOrigin: 'left center',
                  transform: on ? 'scaleX(1)' : 'scaleX(0)',
                  opacity: on ? 1 : 0,
                  transition: 'transform .32s cubic-bezier(.2,.8,.2,1), opacity .24s ease'
                }} />
              </button>
            );
          })}
        </div>

        {tab === '요약 리포트' ? (<>
{/* 한 줄 진단 */}
        <div style={{ display: 'flex', alignItems: 'flex-start', gap: 20, paddingBottom: 30, borderBottom: '1px solid var(--line)' }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 10 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <span style={{ width: 5, height: 5, borderRadius: 3, background: 'var(--brand)' }} />
              <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: 'var(--brand)', letterSpacing: '.04em' }}>2025년 9월 – 2026년 8월 분석 요약</span>
            </span>
            <span style={{ font: '700 26px/1.5 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', textWrap: 'pretty' }}>
              매출은 1년째 꾸준하지만, 매달 25일 전후로 현금이 가장 적게 남아요.
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
              급여와 대출 상환 295만원이 25일에 함께 빠지는데, 카드 정산은 그보다 열흘 앞선 10일에 들어와요.
              지난 1년 동안 이 시기에 잔액이 3번 300만원 아래로 내려갔어요.
            </span>
          </span>
        </div>

        {/* 이번 달 요약 */}
        <Section title="8월 1일부터 오늘까지 실제로 오간 돈"
          right={<MoreLink label="돈 흐름 보기" onClick={() => setTab('돈 흐름')} />}>
          <div style={{ display: 'flex' }}>
            {[
              ['들어온 돈', '15,300,000원', 'var(--money-in)', '지난달보다 +11%'],
              ['나간 돈', '8,330,000원', 'var(--money-out)', '지난달과 비슷'],
              ['남은 돈', '6,970,000원', 'var(--text-title)', '월평균 697만원'],
              ['오늘 잔액', '10,000,000원', 'var(--text-title)', '사업계좌 · 14:03 기준']
            ].map(([k, v, c, note], idx) => (
              <span key={k} style={{
                flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6,
                paddingLeft: idx ? 26 : 0, borderLeft: idx ? '1px solid var(--line-soft)' : 'none',
                marginLeft: idx ? 26 : 0
              }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                <span style={{ font: '700 24px/1.2 var(--font-num)', color: c, fontVariantNumeric: 'tabular-nums' }}>{v}</span>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span>
              </span>
            ))}
          </div>
        </Section>

        {/* 매출 흐름 */}
        <Section title="달마다 들어온 돈" note="지난 1년 동안 달마다 얼마씩 벌었는지 보여드려요."
          right={<span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>단위: 만원</span>}>
          <div style={{ position: 'relative', display: 'flex', alignItems: 'flex-end', gap: 10, height: 158, paddingTop: 18 }}>
            {/* 평균선 */}
            <span style={{
              position: 'absolute', left: 0, right: 0, bottom: 27 + Math.round((avgS / maxS) * 104),
              height: 0, borderTop: '1px dashed var(--ink-300)'
            }} />
            <span style={{
              position: 'absolute', left: 0, top: 0,
              font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)'
            }}>평균 {Math.round(avgS).toLocaleString()}</span>

            {SALES.map((v, k) => {
              const now = k === SALES.length - 1;
              const peak = k === peakK, low = k === lowK;
              const mark = peak ? ['최고', 'var(--brand)'] : low ? ['최저', 'var(--blue-500)'] : null;
              return (
                <button type="button" key={MONTHS[k]}
                  onClick={() => { setFocusM(k); setTab('돈 흐름'); }}
                  title={MONTHS[k] + ' 돈 흐름 보기'}
                  style={{
                    all: 'unset', cursor: 'pointer',
                    flex: 1, position: 'relative', display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 7
                  }}>
                  {mark ? (
                    <span style={{
                      position: 'absolute', top: -18, padding: '2px 6px', whiteSpace: 'nowrap',
                      background: mark[1], color: 'var(--white)',
                      font: 'var(--fw-bold) 9px/1.4 var(--font-ui)'
                    }}>{mark[0]}</span>
                  ) : null}
                  <span style={{
                    font: 'var(--fw-bold) 11px/1 var(--font-num)',
                    color: mark || now ? 'var(--text-title)' : 'var(--text-muted)', fontVariantNumeric: 'tabular-nums'
                  }}>{v.toLocaleString()}</span>
                  <span style={{
                    width: '100%', height: Math.round((v / maxS) * 104),
                    background: mark ? mark[1] : now ? 'var(--ink-900)' : 'var(--ink-300)'
                  }} />
                  <span style={{
                    font: 'var(--fw-' + (now ? 'bold' : 'regular') + ') 11px/1 var(--font-ui)',
                    color: now ? 'var(--text-title)' : 'var(--text-muted)'
                  }}>{MONTHS[k]}{now ? ' · 이번 달' : ''}</span>
                </button>
              );
            })}
          </div>
        </Section>

        
        {/* 이상 변화 미리보기 */}
        <Section title="평소보다 눈에 띄는 날이 있어요"
          right={<MoreLink label={ANOMALIES.length + '건 모두 보기'} onClick={() => setTab('평소와 다른 점')} />}>
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 16 }}>
            {ANOMALIES.slice(0, 3).map(a => (
              <button type="button" key={a.id} onClick={() => { setTab('평소와 다른 점'); setOpenA(a.id); }} style={{
                all: 'unset', cursor: 'pointer', boxSizing: 'border-box',
                display: 'flex', flexDirection: 'column', gap: 8, padding: '18px 20px',
                border: '1px solid var(--line)'
              }}>
                <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                  <span style={{
                    width: 22, height: 22, flex: '0 0 auto', borderRadius: 11,
                    display: 'flex', alignItems: 'center', justifyContent: 'center',
                    background: a.dir === 'up' ? '#D92D20' : '#1B62D4', color: 'var(--white)',
                    font: 'var(--fw-bold) 11px/1 var(--font-ui)'
                  }}>{a.dir === 'up' ? '↑' : '↓'}</span>
                  <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{a.when} · {a.days}</span>
                </span>
                <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.5 var(--font-ui)', color: 'var(--text-title)', textWrap: 'pretty' }}>{a.title}</span>
                <span style={{
                  font: 'var(--fw-bold) 20px/1.2 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                  color: a.dir === 'up' ? '#D92D20' : '#1B62D4'
                }}>
                  {a.pct > 0 ? '+' : ''}{a.pct}%
                </span>
              </button>
            ))}
          </div>
        </Section>
</>) : null}

        {howto ? <prototypeWindow.ForecastHowto onClose={() => setHowto(false)} /> : null}

        {tab === '돈 흐름' ? (<>

        {/* 달마다 저장된 실적 */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
            <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>달마다 오간 돈</span>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>단위: 만원</span>
          </span>

          <span style={{ display: 'flex', gap: 4, paddingTop: 20 }}>
            {MONTHS.map((m, k) => {
              const on = k === focusM;
              const today = k === NOW_M;
              return (
                <button type="button" key={m} onClick={() => setFocusM(k)} style={{
                  all: 'unset', cursor: 'pointer', position: 'relative', flex: 1, minWidth: 0, boxSizing: 'border-box',
                  display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 6, padding: '10px 0 9px',
                  background: on ? 'var(--ink-900)' : 'var(--ivory-100)',
                  outline: today && !on ? '1px solid var(--brand)' : 'none', outlineOffset: -1,
                  transition: 'background .16s'
                }}>
                  {today ? (
                    <span style={{
                      position: 'absolute', top: -19, left: '50%', transform: 'translateX(-50%)',
                      display: 'inline-flex', flexDirection: 'column', alignItems: 'center'
                    }}>
                      <span style={{
                        padding: '3px 8px', whiteSpace: 'nowrap',
                        background: 'var(--brand)', color: 'var(--white)',
                        font: 'var(--fw-bold) 10px/1.4 var(--font-ui)', letterSpacing: '.04em'
                      }}>오늘 · {m}</span>
                      <span style={{
                        width: 0, height: 0,
                        borderLeft: '4px solid transparent', borderRight: '4px solid transparent',
                        borderTop: '4px solid var(--brand)'
                      }} />
                    </span>
                  ) : null}
                  <span style={{
                    font: 'var(--fw-bold) 11px/1 var(--font-ui)',
                    color: on ? 'var(--white)' : 'var(--text-muted)'
                  }}>{m}</span>
                  <span style={{
                    font: 'var(--fw-bold) 12px/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                    color: on ? 'var(--white)' : 'var(--text-title)'
                  }}>{(SALES[k] - SPEND[k]).toLocaleString()}</span>
                </button>
              );
            })}
          </span>

        </div>

        {/* 지금 쓸 수 있는 돈 */}
        <div style={{ display: 'flex', alignItems: 'flex-start', gap: 34, paddingBottom: 28, borderBottom: '1px solid var(--line)' }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 10 }}>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
              {isNow ? '지금 마음 편히 쓸 수 있는 돈' : mName + '에 실제로 남은 돈'}
            </span>
            <span style={{ font: '700 44px/1.1 var(--font-num)', color: 'var(--text-title)', fontVariantNumeric: 'tabular-nums', letterSpacing: '-.02em' }}>
              {isNow ? '2,190,000원' : wonStr((SALES[focusM] - SPEND[focusM]) * 10000)}
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
              {isNow
                ? '통장에 1,000만원이 있지만, 이번 달 남은 고정비 610만원과 부가세로 떼둘 172만원을 빼면 이만큼이 남아요.'
                : mName + '에는 ' + SALES[focusM].toLocaleString() + '만원이 들어오고 ' + SPEND[focusM].toLocaleString() + '만원이 나갔어요. 지난 달이라 확정된 숫자예요.'}
            </span>
          </span>
        </div>

        {/* 고른 달 요약 */}
        <div style={{ paddingBottom: 28, borderBottom: '1px solid var(--line)' }}>
          <span key={'fm' + focusM} style={{
            display: 'flex', animation: 'lfRise .3s cubic-bezier(.22,.8,.2,1) both'
          }}>
            {[
              [MONTHS[focusM] + ' 들어온 돈', SALES[focusM], 'var(--money-in)'],
              [MONTHS[focusM] + ' 나간 돈', -SPEND[focusM], 'var(--money-out)'],
              [MONTHS[focusM] + ' 남은 돈', SALES[focusM] - SPEND[focusM], 'var(--text-title)'],
              ['평균보다', (SALES[focusM] - SPEND[focusM]) - Math.round(SALES.reduce((a2, b2, k2) => a2 + b2 - SPEND[k2], 0) / 12), null,
                '보통 달에는 ' + Math.round(SALES.reduce((a2, b2, k2) => a2 + b2 - SPEND[k2], 0) / 12).toLocaleString() + '만원이 남아요']
            ].map(([k2, v, c, note], idx) => (
              <span key={k2} style={{
                flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6,
                paddingLeft: idx ? 24 : 0, marginLeft: idx ? 24 : 0,
                borderLeft: idx ? '1px solid var(--line-soft)' : 'none'
              }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{k2}</span>
                <span style={{
                  font: '700 24px/1.15 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                  color: c || (v < 0 ? '#1B62D4' : 'var(--money-in)')
                }}>{(v > 0 && c === null ? '+' : '') + v.toLocaleString()}만원{c === null ? (v < 0 ? ' 적어요' : ' 많아요') : ''}</span>
                {note ? (
                  <span style={{ font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span>
                ) : null}
              </span>
            ))}
          </span>
        </div>

        {/* 앞으로 30일 */}
        <Section title={isNow ? '앞으로 30일, 통장에 남는 돈' : mName + ' 한 달, 통장에 남은 돈'}
          note={isNow
            ? '지금까지의 흐름대로 흘러가면 이렇게 돼요. ' + mNum + '월 25일에 가장 적게 남아요.'
            : mName + '에 실제로 오간 돈이에요. ' + mNum + '월 25일에 가장 적게 남았어요.'}
          right={<span style={{ display: 'flex', gap: 16, font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
              <span style={{ width: 14, height: 2, background: 'var(--ink-900)' }} />{isNow ? '예상 잔액' : '실제 잔액'}
            </span>
            <span style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
              <span style={{ width: 14, height: 0, borderTop: '1px dashed #D92D20' }} />지키고 싶은 300만원
            </span>
            <button type="button" onClick={() => setHowto(true)} title="어떻게 계산하나요?" style={{
              all: 'unset', cursor: 'pointer', width: 20, height: 20, borderRadius: 10, boxSizing: 'border-box',
              display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
              border: '1px solid var(--line-strong)', color: 'var(--text-muted)',
              font: 'var(--fw-bold) 11px/1 var(--font-ui)'
            }}>?</button>
          </span>}>
          {(() => {
            const DAYS = [
              [1, -1800000], [3, 0], [5, 0], [7, 310000], [10, 1240000], [12, 0], [14, 862000],
              [15, -377000], [17, 0], [19, -480000], [21, 310000], [23, -215000],
              [25, -2950000], [27, 690000], [29, 0], [30, 420000]
            ];
            let bal = Math.round(10000000 * mScale);
            const pts = DAYS.map(([d, delta]) => { bal += delta; return { d, bal, delta }; });
            const floorV = 3000000;
            const lows = pts.reduce((m, p) => (p.bal < m.bal ? p : m), pts[0]);
            const W = 1180, H = 176;
            const yMin = Math.min(...pts.map(p => p.bal), floorV) * 0.86;
            const yMax = Math.max(...pts.map(p => p.bal)) * 1.06;
            const px = i => 6 + i * ((W - 12) / (pts.length - 1));
            const py = v => H - ((v - yMin) / (yMax - yMin)) * H;
            const line = pts.map((p, i) => px(i).toFixed(1) + ',' + py(p.bal).toFixed(1)).join(' ');
            const area = '6,' + H + ' ' + line + ' ' + (W - 6) + ',' + H;
            const lowI = pts.indexOf(lows);
            return (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 9 }}>
                <div style={{ position: 'relative', paddingTop: 26 }}>
                  <svg viewBox={'0 0 ' + W + ' ' + H} width="100%" height={H} preserveAspectRatio="none" style={{ display: 'block', overflow: 'visible' }}>
                    <rect x="0" y={py(floorV)} width={W} height={Math.max(0, H - py(floorV))} fill="#FDF1F0" />
                    <line x1="0" y1={py(floorV)} x2={W} y2={py(floorV)} stroke="#D92D20" strokeWidth="1" strokeDasharray="5 4" />
                    <polygon points={area} fill="var(--ivory-100)" />
                    <polyline points={line} fill="none" stroke="var(--ink-900)" strokeWidth="2" />
                    {pts.map((p, i) => (
                      <circle key={p.d} cx={px(i)} cy={py(p.bal)} r={i === lowI ? 5 : 2.4}
                        fill={i === lowI ? '#D92D20' : 'var(--ink-900)'}
                        stroke={i === lowI ? 'var(--white)' : 'none'} strokeWidth="1.6" />
                    ))}
                  </svg>
                  <span style={{
                    position: 'absolute', left: (px(lowI) / W * 100) + '%', top: (26 + py(lows.bal) - 10) + 'px',
                    transform: 'translate(-50%, -100%)', whiteSpace: 'nowrap',
                    display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 3
                  }}>
                    <span style={{
                      padding: '5px 10px', background: '#D92D20', color: 'var(--white)',
                      display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 2
                    }}>
                      <span style={{ font: 'var(--fw-bold) 10px/1.3 var(--font-ui)' }}>
                        {isNow ? '가장 적게 남는 날' : '가장 적게 남았던 날'}
                      </span>
                      <span style={{ font: 'var(--fw-bold) 13px/1.2 var(--font-num)', fontVariantNumeric: 'tabular-nums' }}>
                        {mNum}월 25일 · {Math.round(lows.bal / 10000).toLocaleString()}만원
                      </span>
                    </span>
                    <span style={{
                      width: 0, height: 0,
                      borderLeft: '5px solid transparent', borderRight: '5px solid transparent',
                      borderTop: '5px solid #D92D20'
                    }} />
                  </span>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', font: 'var(--fw-regular) 10px/1 var(--font-num)', color: 'var(--text-muted)' }}>
                  <span>{mNum}.1</span><span>{mNum}.10</span><span>{mNum}.20</span><span>{mNum}.30</span>
                </div>
              </div>
            );
          })()}
        </Section>

        {/* 이번 달 큰 지출 예정 */}
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16, alignItems: 'stretch' }}>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 20, padding: 28, border: '1px solid var(--line)', boxSizing: 'border-box' }}>
            <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
              <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{isNow ? '이번 달 나갈 돈' : mName + ' 고정비'}</span>
              <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{isNow ? '남은 4건' : '큰 지출 4건'}</span>
              <span style={{ font: '700 19px/1 var(--font-num)', color: 'var(--money-out)', fontVariantNumeric: 'tabular-nums' }}>{wonStr(outSum)}</span>
            </span>
            <div style={{ display: 'flex', flexDirection: 'column' }}>
              {outRows.map(([when, name, sub, amt, left], k) => (
                <span key={when + name} style={{
                  display: 'flex', alignItems: 'center', gap: 13, padding: '13px 0',
                  borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
                }}>
                  <span style={{ width: 58, display: 'flex', flexDirection: 'column', gap: 2 }}>
                    <span style={{ font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-num)', color: 'var(--text-title)' }}>{when}</span>
                    <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{isNow ? left : '완료'}</span>
                  </span>
                  <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 2 }}>
                    <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{name}</span>
                    <span style={{ font: 'var(--fw-regular) 11px/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{sub}</span>
                  </span>
                  <span style={{
                    font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', color: 'var(--text-title)',
                    fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap'
                  }}>-{wonStr(amt)}</span>
                </span>
              ))}
              <span style={{ borderTop: '1px solid var(--line)' }} />
            </div>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 20, padding: 28, border: '1px solid var(--line)', boxSizing: 'border-box' }}>
            <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
              <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{isNow ? '들어올 돈' : mName + ' 정산 입금'}</span>
              <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{isNow ? '정산 대기 4건' : '입금 4건'}</span>
              <span style={{ font: '700 19px/1 var(--font-num)', color: 'var(--money-in)', fontVariantNumeric: 'tabular-nums' }}>{wonStr(inSum)}</span>
            </span>
            <div style={{ display: 'flex', flexDirection: 'column' }}>
              {inRows.map(([when, who, sub, amt, late], k) => (
                <span key={who} style={{
                  display: 'flex', alignItems: 'center', gap: 13, padding: '13px 0',
                  borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
                }}>
                  <span style={{
                    width: 58, font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-num)',
                    color: late ? '#D92D20' : 'var(--text-title)'
                  }}>{when}</span>
                  <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 2 }}>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                      <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{who}</span>
                      {late ? <span style={{
                        padding: '2px 6px', border: '1px solid #D92D20',
                        font: 'var(--fw-bold) 10px/1.4 var(--font-ui)', color: '#D92D20'
                      }}>{late}</span> : null}
                    </span>
                    <span style={{ font: 'var(--fw-regular) 11px/1.3 var(--font-ui)', color: 'var(--text-muted)' }}>{sub}</span>
                  </span>
                  <span style={{
                    font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', color: 'var(--money-in)',
                    fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap'
                  }}>+{wonStr(amt)}</span>
                </span>
              ))}
              <span style={{ borderTop: '1px solid var(--line)' }} />
            </div>
          </div>
        </div>

        {/* 무엇에 쓰나요 */}
        <Section title={isNow ? '무엇에 쓰나요' : mName + '에 무엇에 썼나요'}
          note={(isNow ? '월평균 ' : mName + ' ') + Math.round(costSum / 10000).toLocaleString() + '만원을 이렇게 썼어요. 작년 같은 달과 비교했어요.'}
          right={<MoreLink label="자세히 확인하기" onClick={onDetail} />}>
          <div style={{ display: 'flex', flexDirection: 'column' }}>
            {[
              ...costRows.map(c2 => [c2[0], c2[1], Math.round(c2[1] / costSum * 100), c2[2]])
            ].map(([name, amt, pct, yoy], k) => {
              const rising = yoy !== '0%';
              return (
                <span key={name} style={{
                  display: 'flex', alignItems: 'center', gap: 16, padding: '14px 0',
                  borderTop: '1px solid ' + (k ? 'var(--line-soft)' : 'var(--line)')
                }}>
                  <span style={{ width: 74, font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{name}</span>
                  <span style={{ flex: 1, minWidth: 0, height: 8, background: 'var(--ivory-100)' }}>
                    <span style={{ display: 'block', width: pct + '%', height: '100%', background: k ? 'var(--ink-300)' : 'var(--ink-900)' }} />
                  </span>
                  <span style={{ width: 34, textAlign: 'right', font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-num)', color: 'var(--text-muted)' }}>{pct}%</span>
                  <span style={{
                    width: 100, textAlign: 'right', whiteSpace: 'nowrap',
                    font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)', color: 'var(--text-title)', fontVariantNumeric: 'tabular-nums'
                  }}>{amt.toLocaleString()}원</span>
                  <span style={{
                    width: 74, textAlign: 'right', whiteSpace: 'nowrap',
                    font: 'var(--fw-' + (rising ? 'bold' : 'regular') + ') var(--fs-xs)/1 var(--font-ui)',
                    color: rising ? '#D92D20' : 'var(--text-muted)'
                  }}>{rising ? '작년 ' + yoy : '작년과 같음'}</span>
                </span>
              );
            })}
            <span style={{ borderTop: '1px solid var(--line)' }} />
          </div>
        </Section>

                </>) : null}

        {tab === '평소와 다른 점' ? (<>

        {/* 이상 변화 */}
        <div style={{ display: 'flex', alignItems: 'flex-start', gap: 34, paddingBottom: 26, borderBottom: '1px solid var(--line)' }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 10 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <span style={{ width: 5, height: 5, borderRadius: 3, background: 'var(--brand)' }} />
              <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: 'var(--brand)', letterSpacing: '.04em' }}>평소와 다른 점</span>
            </span>
            <span style={{ font: '700 26px/1.5 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', textWrap: 'pretty' }}>
              눈에 띄는 변화 4건 중 2건은 지금도 이어지고 있어요.
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
              지난 1년 같은 조건의 값과 비교했어요. 평소 범위를 벗어난 값만 골라 보여드려요.
            </span>
          </span>
          <span style={{ flex: '0 0 auto', display: 'flex' }}>
            {[['이어지는 변화', '2건', 'var(--brand)'], ['한 번뿐인 일', '2건', 'var(--text-title)'], ['이번 달 현금 영향', '-740,000원', 'var(--money-out)']].map(([k, v, c], idx) => (
              <span key={k} style={{
                display: 'flex', flexDirection: 'column', gap: 6, minWidth: 116,
                paddingLeft: idx ? 24 : 0, marginLeft: idx ? 24 : 0,
                borderLeft: idx ? '1px solid var(--line-soft)' : 'none'
              }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                <span style={{ font: '700 21px/1.2 var(--font-num)', color: c, fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap' }}>{v}</span>
              </span>
            ))}
          </span>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16 }}>
          {ANOMALIES.map(a => {
            const up = a.dir === 'up';
            const lo = a.band[0], hi = a.band[1];
            const vals = a.series;
            const n = vals.length;
            const W = 520, H = 108, PAD = 10;
            const yMax = Math.max(...vals, hi) * 1.14;
            const px = i => PAD + i * ((W - PAD * 2) / (n - 1));
            const py = v => H - (v / yMax) * H;
            const isOut = i => a.outTo != null ? i === a.outFrom : i >= a.outFrom;
            const line = vals.map((v, i) => px(i).toFixed(1) + ',' + py(v).toFixed(1)).join(' ');
            const lastOut = a.outTo != null ? a.outTo : n - 1;
            const man = v => Math.round(Math.abs(v) / 10000).toLocaleString() + '만원';

            return (
              <div key={a.id} style={{
                display: 'flex', flexDirection: 'column', gap: 18, padding: 26,
                border: '1px solid var(--line)', boxSizing: 'border-box'
              }}>
                {/* 제목 */}
                <span style={{ display: 'flex', alignItems: 'flex-start', gap: 11 }}>
                  <span style={{
                    width: 26, height: 26, flex: '0 0 auto', marginTop: 1, borderRadius: 13,
                    display: 'flex', alignItems: 'center', justifyContent: 'center',
                    background: up ? '#D92D20' : '#1B62D4', color: 'var(--white)',
                    font: 'var(--fw-bold) 13px/1 var(--font-ui)'
                  }}>{up ? '↑' : '↓'}</span>
                  <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
                    <span style={{ font: '700 17px/1.45 var(--font-ui)', color: 'var(--text-title)', textWrap: 'pretty' }}>{a.title}</span>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 7, flexWrap: 'wrap' }}>
                      <span style={{
                        padding: '2px 7px',
                        border: '1px solid ' + (a.days === '하루' ? 'var(--line-strong)' : 'var(--brand)'),
                        font: 'var(--fw-bold) 10px/1.5 var(--font-ui)',
                        color: a.days === '하루' ? 'var(--text-muted)' : 'var(--brand)'
                      }}>{a.days === '하루' ? '한 번뿐' : a.days}</span>
                      <span style={{ font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{a.when} · {a.where}</span>
                    </span>
                  </span>
                </span>

                {/* 차이 금액 */}
                <span style={{ display: 'flex', alignItems: 'flex-end', gap: 14 }}>
                  <span style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
                    <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>평소와 차이</span>
                    <span style={{
                      font: '700 30px/1.1 var(--font-num)', fontVariantNumeric: 'tabular-nums', letterSpacing: '-.02em',
                      color: up ? '#D92D20' : '#1B62D4'
                    }}>{a.diff > 0 ? '+' : '−'}{man(a.diff)}</span>
                  </span>
                  <span style={{
                    paddingBottom: 5, font: 'var(--fw-bold) 14px/1 var(--font-num)',
                    color: up ? '#D92D20' : '#1B62D4', fontVariantNumeric: 'tabular-nums'
                  }}>{a.pct > 0 ? '+' : ''}{a.pct}%</span>
                </span>

                {/* 시계열 + 평소 범위 */}
                <span style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
                  <span style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
                    <span style={{ flex: 1, font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-body)' }}>{a.unit}</span>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 5, font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                      <span style={{ width: 10, height: 7, background: 'var(--ivory-100)', border: '1px solid var(--line)' }} />
                      평소 범위
                    </span>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 5, font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                      <span style={{ width: 7, height: 7, borderRadius: 4, background: up ? '#D92D20' : '#1B62D4' }} />
                      벗어난 값
                    </span>
                  </span>

                  <span style={{ position: 'relative', display: 'block', paddingTop: 22 }}>
                    <svg viewBox={'0 0 ' + W + ' ' + H} width="100%" height="108" preserveAspectRatio="none" style={{ display: 'block', overflow: 'visible' }}>
                      <rect x="0" y={py(hi)} width={W} height={Math.max(2, py(lo) - py(hi))} fill="var(--ivory-100)" />
                      <line x1="0" y1={py(hi)} x2={W} y2={py(hi)} stroke="var(--line)" strokeWidth="1" />
                      <line x1="0" y1={py(lo)} x2={W} y2={py(lo)} stroke="var(--line)" strokeWidth="1" />
                      <line x1="0" y1={py(a.base)} x2={W} y2={py(a.base)} stroke="var(--ink-300)" strokeWidth="1" strokeDasharray="4 4" />
                      <polyline points={line} fill="none" stroke="var(--ink-300)" strokeWidth="1.5" />
                      {vals.map((v, i) => isOut(i) ? (
                        <circle key={i} cx={px(i)} cy={py(v)} r="4.5" fill={up ? '#D92D20' : '#1B62D4'} stroke="var(--white)" strokeWidth="1.5" />
                      ) : (
                        <circle key={i} cx={px(i)} cy={py(v)} r="2.2" fill="var(--ink-300)" />
                      ))}
                    </svg>
                    <span style={{
                      position: 'absolute', left: (px(lastOut) / W * 100) + '%', top: (22 + py(vals[lastOut])) + 'px',
                      transform: 'translate(' + (lastOut === 0 ? '0' : lastOut === n - 1 ? '-100%' : '-50%') + ', ' + (up ? '-120%' : '40%') + ')', whiteSpace: 'nowrap',
                      padding: '2px 6px', background: up ? '#D92D20' : '#1B62D4', color: 'var(--white)',
                      font: 'var(--fw-bold) 10px/1.4 var(--font-num)'
                    }}>{won(vals[lastOut])}</span>
                    <span style={{
                      position: 'absolute', right: 2, top: Math.min(22 + py(a.base), 22 + H - 4) + 'px',
                      transform: 'translateY(-115%)', whiteSpace: 'nowrap',
                      font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)'
                    }}>평소 {man(a.base)}</span>
                  </span>

                  <span style={{ display: 'flex', justifyContent: 'space-between', font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                    {a.axis.map(t => <span key={t}>{t}</span>)}
                  </span>
                </span>

                {/* 해석 · 영향 */}
                <span style={{ display: 'flex', flexDirection: 'column', gap: 10, paddingTop: 4, borderTop: '1px solid var(--line-soft)' }}>
                  <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.7 var(--font-ui)', color: 'var(--text-body)', textWrap: 'pretty' }}>{a.why}</span>
                  <span style={{ display: 'flex', gap: 9 }}>
                    <span style={{
                      width: 3, flex: '0 0 auto', background: up ? '#D92D20' : '#1B62D4'
                    }} />
                    <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                      <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}>현금에 미치는 영향</span>
                      <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.7 var(--font-ui)', color: 'var(--text-title)', textWrap: 'pretty' }}>{a.impact}</span>
                    </span>
                  </span>
                </span>

                <span style={{ display: 'flex', gap: 8 }}>
                  <Button size="sm" variant="secondary" onClick={onCreate}>계획에 반영</Button>
                  <Button size="sm" variant="ghost">평소예요</Button>
                </span>
              </div>
            );
          })}
        </div>
        </>) : null}
      </div>
    );
  };

  /* 저장한 계획 — 시뮬레이션 대시보드 하위 탭 */
  /* 저장한 계획 — 저장해 둔 시뮬레이션 결과를 다시 보고, 아직 맞는지 확인합니다 */
  prototypeWindow.SavedPlans = function SavedPlans({ onOpen, onNew, onEdit, drafts = [], extra = [], active: activeProp, onActive, hasRun = true }) {
    if (!hasRun) {
      return (
        <div style={{
          flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column',
          alignItems: 'center', justifyContent: 'center', gap: 14, paddingBottom: 70
        }}>
          <span style={{
            width: 46, height: 46, display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
            border: '1.5px solid var(--line-strong)', color: 'var(--ink-300)'
          }}>{prototypeWindow.lineIcon('box', 22)}</span>
          <span style={{ font: '700 22px/1.4 var(--font-ui)', color: 'var(--text-title)' }}>아직 저장한 계획이 없어요</span>
          <span style={{
            width: 460, textAlign: 'center', textWrap: 'pretty',
            font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-muted)'
          }}>
            시뮬레이션을 돌리고 마음에 드는 계획을 저장하면, 여기에 쌓아두고 저장할 때의 예측이 아직 맞는지 확인할 수 있어요.
          </span>
          <span style={{ paddingTop: 6 }}>
            <Button variant="primary" size="lg" trailing="›" onClick={onNew}>시뮬레이션 돌려보기</Button>
          </span>
        </div>
      );
    }
    const [report, setReport] = React.useState(null);
    const [hi, setHi] = React.useState(null);
    const [ownActive, setOwnActive] = React.useState(prototypeWindow.ACTIVE_PLAN);
    const active = activeProp || ownActive;
    const setActive = n => { if (onActive) onActive(n); else setOwnActive(n); };
    const M = prototypeWindow.SIM_MONTHS;
    const PLANS = [
      { name: prototypeWindow.ACTIVE_PLAN, what: '직원 1명을 먼저 뽑아 겨울 성수기를 받고, 12월에 커피머신을 바꿔요', season: '2026 하반기', type: '균형형', state: 'ACTIVE',
        savedLow: 391, nowLow: 87, lowM: 3, end: 1575, saved: '2026.08.20', re: '오늘 09:12',
        cards: prototypeWindow.ACTIVE_PLAN_CARDS,
        done: 2, why: '11월 매출이 예상보다 3% 낮게 들어와서, 12월 장비 구입 때 여유가 줄었어요.' },
      { name: '9월 채용, 장비는 내년', what: '지금 바로 직원을 뽑아 매출을 올리고, 큰 지출은 내년으로 미뤄요', season: '2026 하반기', type: '성장형', state: 'SAVED',
        savedLow: -124, nowLow: -186, lowM: 2, end: 1820, saved: '2026.08.18', re: '3일 전',
        cards: [['직원 채용', 0, 1], ['광고비 집행', 2, 4], ['배달앱 입점', 4, 5]],
        done: 0, why: '채용을 앞당기면 11월에 잔액이 마이너스로 내려가요.' },
      { name: '가격 인상만 하기', what: '큰 지출 없이 가격을 올려 남는 돈을 늘려요', season: '2026 하반기', type: '안정형', state: 'SAVED',
        savedLow: 620, nowLow: 604, lowM: 8, end: 1340, saved: '2026.08.11', re: '3일 전',
        cards: [['가격 인상', 0, 1], ['신메뉴 출시', 5, 6]],
        done: 0, why: '장비를 내년으로 미루면 1년 내내 620만원 위를 지켜요.' },
      { name: '성수기 알바 2명 + 신메뉴', what: '7–8월에 아르바이트를 늘리고 여름 신메뉴를 냈어요', season: '2026 상반기', type: '성장형', state: 'ARCHIVED',
        savedLow: 1020, nowLow: null, lowM: 11, end: 1980, saved: '2026.06.30', re: '보관됨',
        cards: [['알바 채용', 10, 11], ['신메뉴 출시', 10, 11]],
        done: 2, why: '7–8월 아르바이트 2명을 실제로 뽑았고, 계획대로 끝났어요.' }
    ];
    const ALL = [
      ...extra,
      ...drafts.map(t => ({ name: t.name, what: '아직 카드를 놓는 중이에요', season: '작성 중', type: '—', state: 'DRAFT',
        savedLow: null, nowLow: null, lowM: null, end: null, saved: '임시저장', re: t.when,
        cards: [], done: 0, why: t.note, editable: true })),
      ...PLANS
    ];
    const SEASONS = ['전체', ...Array.from(new Set(ALL.map(p => p.season)))];
    const [season, setSeason] = React.useState('전체');
    const [pick, setPick] = React.useState(activeProp || prototypeWindow.ACTIVE_PLAN);
    React.useEffect(() => { if (activeProp) setPick(activeProp); }, [activeProp]);
    const list = season === '전체' ? ALL : ALL.filter(p => p.season === season);
    /* 지금 값은 저장한 카드 배치에서 다시 계산합니다 */
    ALL.forEach(p => {
      if (p.state === 'ACTIVE' || p.state === 'SAVED') p.state = p.name === active ? 'ACTIVE' : 'SAVED';
      const st = p.state === 'ARCHIVED' ? null : prototypeWindow.simPlanStats(p.cards);
      p.nowLow = st ? st.low : null;
      p.lowM = st ? st.lowM : p.lowM;
      if (st) p.end = st.end;
    });
    const cur = ALL.find(p => p.name === pick) || ALL[0];
    const drift = cur.savedLow != null && cur.nowLow != null ? cur.nowLow - cur.savedLow : null;
    const won = v => (v > 0 ? '+' : '') + v.toLocaleString() + '만원';

    const STATE = {
      ACTIVE: ['목표', 'var(--money-in)'], SAVED: ['저장함', 'var(--text-muted)'],
      DRAFT: ['작성 중', 'var(--ink-300)'], ARCHIVED: ['지난 계획', 'var(--ink-300)']
    };

    /* 카드 흐름 — 12개월 축 위에 카드가 언제 실행되는지 */
    const Timeline = ({ cards, lowM, compact, onPick, active }) => (
      <span style={{ display: 'flex', flexDirection: 'column', gap: compact ? 3 : 6 }}>
        {!compact ? (
          <span style={{ display: 'flex' }}>
            {M.map((m, k) => (
              <span key={m} style={{
                flex: 1, textAlign: 'center',
                font: 'var(--fw-' + (k === lowM ? 'bold' : 'regular') + ') 10px/1 var(--font-ui)',
                color: k === lowM ? 'var(--brand)' : 'var(--text-muted)'
              }}>{m}</span>
            ))}
          </span>
        ) : null}
        {cards.length === 0 ? (
          <span style={{ height: compact ? 6 : 22, background: 'var(--ivory-100)' }} />
        ) : cards.map(([n, a, b], idx) => (
          <span key={n} style={{ position: 'relative', display: 'block', height: compact ? 6 : 22 }}>
            <span style={{ position: 'absolute', inset: 0, background: 'var(--ivory-100)' }} />
            {lowM != null && !compact ? (
              <span style={{
                position: 'absolute', top: 0, bottom: 0,
                left: (lowM / 12 * 100) + '%', width: (1 / 12 * 100) + '%',
                background: 'rgba(232,68,44,.1)'
              }} />
            ) : null}
            <button type="button" disabled={!onPick} onClick={() => onPick && onPick(active === n ? null : n)} style={{
              all: 'unset', cursor: onPick ? 'pointer' : 'default',
              position: 'absolute', top: 0, bottom: 0,
              left: (a / 12 * 100) + '%', width: ((b - a + 1) / 12 * 100) + '%',
              background: active === n ? 'var(--brand)' : idx % 2 ? 'var(--ink-300)' : 'var(--ink-900)',
              display: 'flex', alignItems: 'center', paddingLeft: compact ? 0 : 7, boxSizing: 'border-box',
              transition: 'background .18s'
            }}>
              {compact ? null : (
                <span style={{ font: 'var(--fw-bold) 10px/1 var(--font-ui)', color: 'var(--white)', whiteSpace: 'nowrap' }}>{n}</span>
              )}
            </button>
          </span>
        ))}
      </span>
    );

    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 26 }}>

        {/* 저장한 리포트를 그대로 다시 봅니다 */}
        {report ? (
          <span onClick={() => setReport(null)} style={{
            position: 'fixed', inset: 0, zIndex: 200, background: 'var(--scrim)',
            display: 'flex', alignItems: 'flex-start', justifyContent: 'center', padding: '32px 24px', overflow: 'auto'
          }}>
            <span onClick={e => e.stopPropagation()} style={{
              width: 1180, maxWidth: '100%', boxSizing: 'border-box',
              display: 'flex', flexDirection: 'column', background: 'var(--white)', boxShadow: 'var(--shadow-modal)'
            }}>
              <span style={{
                display: 'flex', alignItems: 'center', gap: 14, padding: '18px 28px',
                borderBottom: '1px solid var(--line)'
              }}>
                <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                  <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)', letterSpacing: '.04em' }}>
                    {report.saved} 저장한 리포트
                  </span>
                  <span style={{ font: '700 19px/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{report.name}</span>
                </span>
                <Button variant="secondary" size="lg" icon="‹" onClick={() => onEdit && onEdit(report)}>배치 다시 하기</Button>
                <button type="button" onClick={() => setReport(null)} aria-label="닫기" style={{
                  all: 'unset', cursor: 'pointer', width: 30, height: 30, flex: '0 0 auto',
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  border: '1px solid var(--line)', color: 'var(--text-body)', font: 'var(--fw-regular) 15px/1 var(--font-ui)'
                }}>×</button>
              </span>
              <span style={{ display: 'flex', padding: '26px 28px 30px' }}>
                <prototypeWindow.SimReport hideTopEdit type={report.type} picked={report.cards.map(c => c[0])}
                  spans={Object.fromEntries(report.cards.map(c => [c[0], [c[1], c[2]]]))}
                  onEdit={() => onEdit && onEdit(report)} onSave={() => setReport(null)} />
              </span>
            </span>
          </span>
        ) : null}

        <div style={{ display: 'flex', alignItems: 'flex-end', gap: 16 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
            <span style={{ font: '700 24px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>시뮬레이션 히스토리</span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
              저장한 뒤에도 새 거래가 들어오면 매일 다시 계산해요. 저장할 때의 예측이 아직 맞는지 확인해보세요.
            </span>
          </span>
          <Button variant="primary" size="lg" trailing="›" onClick={onNew}>새 계획 만들기</Button>
        </div>

        {/* 고른 계획 상세 */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 22, padding: 28, boxSizing: 'border-box', border: '1px solid var(--line-strong)' }}>
          <span style={{ display: 'flex', alignItems: 'flex-start', gap: 20 }}>
            <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6 }}>
              <span style={{ display: 'flex', alignItems: 'center', gap: 9 }}>
                <span style={{ width: 5, height: 5, borderRadius: 3, background: STATE[cur.state][1] }} />
                <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: STATE[cur.state][1], letterSpacing: '.04em' }}>
                  {cur.state === 'ACTIVE' ? '지금 목표로 삼은 계획' : STATE[cur.state][0]}
                </span>
                <span style={{ font: 'var(--fw-regular) 12px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{cur.season} · {cur.type}</span>
              </span>
              <span style={{ font: '700 26px/1.35 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', textWrap: 'pretty' }}>{cur.name}</span>
            </span>
            <span style={{ flex: '0 0 auto', display: 'flex', alignItems: 'center', gap: 10 }}>
              {cur.name === active ? (
                <span style={{
                  display: 'inline-flex', alignItems: 'center', gap: 7, padding: '10px 15px',
                  background: 'var(--money-in)', color: 'var(--white)'
                }}>
                  <span style={{ font: 'var(--fw-bold) 11px/1 var(--font-ui)' }}>✓</span>
                  <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)' }}>현재 적용 중</span>
                </span>
              ) : cur.state === 'ARCHIVED' ? (
                <span style={{
                  display: 'inline-flex', alignItems: 'center', padding: '10px 15px',
                  border: '1px solid var(--line)', font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)', color: 'var(--ink-300)'
                }}>끝난 계획이에요</span>
              ) : (
                <Button variant="primary" size="lg" onClick={() => setActive(cur.name)}>이 계획을 지금 적용하기</Button>
              )}
              <Button variant="secondary" size="lg" trailing="›" onClick={() => setReport(cur)}>리포트 상세보기</Button>
            </span>
          </span>

          {/* 저장할 때 → 지금 */}
          {/* 값이 있는 칸만 채우고, 없는 칸은 왜 없는지 적습니다 */}
          <span style={{ display: 'flex', alignItems: 'flex-start', gap: 0, padding: '18px 0', borderTop: '1px solid var(--line)', borderBottom: '1px solid var(--line)' }}>
            {[
              ['저장할 때 예측', cur.savedLow, 'var(--text-muted)', null],
              ['지금 다시 계산하면', cur.nowLow, cur.nowLow != null && cur.nowLow < 0 ? 'var(--money-out)' : 'var(--text-title)',
                cur.nowLow != null ? '가장 적게 남는 달 ' + M[cur.lowM] + ' · ' + cur.re + ' 기준'
                  : cur.state === 'ARCHIVED' ? '끝난 계획은 다시 계산하지 않아요' : '카드를 다 놓으면 계산해드려요'],
              ['달라진 만큼', drift, drift != null && drift < 0 ? 'var(--money-out)' : 'var(--money-in)', null],
              ['1년 뒤 잔액 · 예측', cur.end, 'var(--text-title)', null]
            ].map(([k, v, c, note], idx) => (
              <span key={k} style={{
                flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 6,
                paddingLeft: idx ? 24 : 0, borderLeft: idx ? '1px solid var(--line-soft)' : 'none'
              }}>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                <span style={{
                  font: '700 21px/1.15 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                  color: v == null ? 'var(--ink-300)' : c
                }}>{v == null ? '—' : won(v)}</span>
                {note ? (
                  <span style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span>
                ) : null}
              </span>
            ))}
          </span>

          {/* 카드 흐름 */}
          <span style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
              <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>카드 흐름</span>
              <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                {cur.cards.length}장 중 {cur.done}장 실행함 · 붉은 칸이 가장 적게 남는 달
              </span>
            </span>
            <Timeline cards={cur.cards} lowM={cur.lowM} onPick={setHi} active={hi} />
            {/* 주요 결정 카드 — 어떤 결정을 언제, 얼마로 했는지 */}
            <span style={{ display: 'flex', gap: 10, overflowX: 'auto', paddingTop: 6, paddingBottom: 2 }}>
              {cur.cards.map(([n, a, b], idx) => {
                const amt = prototypeWindow.SIM_MONEY ? prototypeWindow.SIM_MONEY[n] : null;
                const done = idx < cur.done;
                return (
                  <button type="button" key={n} onClick={() => setHi(hi === n ? null : n)} style={{
                    all: 'unset', cursor: 'pointer',
                    flex: '0 0 auto', width: 178, boxSizing: 'border-box',
                    display: 'flex', flexDirection: 'column', gap: 9,
                    padding: hi === n ? '13px 14px' : '14px 15px',
                    border: (hi === n ? 2 : 1) + 'px solid ' + (hi === n ? 'var(--brand)' : done ? 'var(--money-in)' : 'var(--line-strong)'),
                    background: hi === n ? 'rgba(232,68,44,.05)' : done ? 'rgba(14,122,80,.04)' : 'var(--white)',
                    transition: 'border-color .18s, background .18s'
                  }}>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                      <span style={{
                        font: 'var(--fw-bold) 9px/1.5 var(--font-ui)', letterSpacing: '.04em',
                        padding: '2px 6px',
                        background: done ? 'var(--money-in)' : 'var(--ivory-100)',
                        color: done ? 'var(--white)' : 'var(--text-muted)'
                      }}>{done ? '실행함' : '예정'}</span>
                      <span style={{ flex: 1, textAlign: 'right', font: 'var(--fw-bold) 11px/1 var(--font-num)', color: 'var(--text-muted)' }}>
                        {M[a]}–{M[b]}
                      </span>
                    </span>
                    <span style={{ font: 'var(--fw-bold) var(--fs-body)/1.35 var(--font-ui)', color: 'var(--text-title)', textWrap: 'pretty' }}>{n}</span>
                    <span style={{
                      font: '700 17px/1 var(--font-num)', fontVariantNumeric: 'tabular-nums',
                      color: amt == null ? 'var(--ink-300)' : amt < 0 ? 'var(--money-out)' : 'var(--money-in)'
                    }}>{amt == null ? '—' : (amt > 0 ? '+' : '') + amt.toLocaleString() + '만원'}</span>
                  </button>
                );
              })}
            </span>
          </span>
        </div>

        {/* 시즌별 목록 */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <span style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ flex: 1, font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>
              시뮬레이션 히스토리 {list.length}개
            </span>
            {SEASONS.map(t => (
              <button type="button" key={t} onClick={() => setSeason(t)} style={{
                all: 'unset', cursor: 'pointer', padding: '7px 14px', borderRadius: 'var(--radius-pill)',
                background: season === t ? 'var(--ink-900)' : 'transparent',
                border: '1px solid ' + (season === t ? 'var(--ink-900)' : 'var(--line)'),
                color: season === t ? 'var(--white)' : 'var(--text-muted)',
                font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)'
              }}>{t}</button>
            ))}
          </span>

          <div style={{ display: 'flex', flexDirection: 'column' }}>
            <span style={{
              display: 'flex', alignItems: 'flex-end', gap: 14, padding: '4px 12px 9px',
              borderBottom: '1px solid var(--ink-900)',
              font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)'
            }}>
              <span style={{ width: 260 }}>계획 · 무엇을 하는 계획인지</span>
              <span style={{ flex: 1 }}>카드 흐름</span>
              <span style={{ width: 92, textAlign: 'right' }}>저장할 때</span>
              <span style={{ width: 92, textAlign: 'right', font: 'var(--fw-bold) 11px/1.4 var(--font-ui)', color: 'var(--brand)' }}>지금</span>
              <span style={{ width: 84, textAlign: 'right' }}>달라진 만큼</span>
              <span style={{ width: 74, textAlign: 'right' }}>재계산</span>
            </span>

            {list.map((p, k) => {
              const on = pick === p.name;
              const d = p.savedLow != null && p.nowLow != null ? p.nowLow - p.savedLow : null;
              return (
                <button type="button" key={p.name} onClick={() => { setPick(p.name); setHi(null); }} style={{
                  all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 14, padding: '13px 12px',
                  borderTop: k ? '1px solid var(--line-soft)' : 'none',
                  background: on ? 'var(--ivory-100)' : 'transparent',
                  boxShadow: on ? 'inset 2px 0 0 var(--ink-900)' : 'none'
                }}>
                  <span style={{ width: 260, display: 'flex', flexDirection: 'column', gap: 3 }}>
                    <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
                      <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{p.name}</span>
                      {p.name === active ? (
                        <span style={{
                          padding: '3px 7px', background: 'var(--money-in)', color: 'var(--white)',
                          font: 'var(--fw-bold) 10px/1.4 var(--font-ui)', whiteSpace: 'nowrap'
                        }}>적용 중</span>
                      ) : (
                        <span style={{ font: 'var(--fw-bold) 10px/1 var(--font-ui)', color: STATE[p.state][1] }}>{STATE[p.state][0]}</span>
                      )}
                    </span>
                    <span style={{ font: 'var(--fw-regular) 11px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{p.what}</span>
                  </span>
                  <span style={{ flex: 1, minWidth: 0 }}>
                    <Timeline cards={p.cards} lowM={null} compact />
                  </span>
                  <span style={{
                    width: 92, textAlign: 'right', font: 'var(--fw-regular) var(--fs-sm)/1 var(--font-num)',
                    fontVariantNumeric: 'tabular-nums', color: 'var(--text-muted)'
                  }}>{p.savedLow == null ? '—' : p.savedLow.toLocaleString()}</span>
                  <span style={{
                    width: 92, textAlign: 'right', font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-num)',
                    fontVariantNumeric: 'tabular-nums',
                    color: p.nowLow == null ? 'var(--ink-300)' : p.nowLow < 0 ? 'var(--money-out)' : 'var(--text-title)'
                  }}>{p.nowLow == null ? '—' : p.nowLow.toLocaleString()}</span>
                  <span style={{
                    width: 84, textAlign: 'right', font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-num)',
                    fontVariantNumeric: 'tabular-nums',
                    color: d == null ? 'var(--ink-300)' : d < 0 ? 'var(--money-out)' : 'var(--money-in)'
                  }}>{d == null ? '—' : (d > 0 ? '+' : '') + d.toLocaleString()}</span>
                  <span style={{ width: 74, textAlign: 'right', font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{p.re}</span>
                </button>
              );
            })}
            <span style={{
              display: 'flex', alignItems: 'center', gap: 14, padding: '9px 12px 0',
              borderTop: '1px solid var(--ink-900)',
              font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)'
            }}>
              <span style={{ flex: 1 }}>가장 적게 남는 달의 잔액을 저장할 때와 지금으로 나란히 놓았어요. 줄이 눌린 계획이 위에 펼쳐져요.</span>
              <span>단위: 만원</span>
            </span>
          </div>
        </div>
      </div>
    );
  };

  /* AI에게 물어보기 — 내용은 다음 단계에서 */
  /* ── AI에게 물어보기 ─────────────────────────────────── */
  const ASK_GROUPS = [
    ['내 가게 데이터', '토스 POS 주문과 연결한 계좌에서 읽은 값이에요.', [
      { key: 'cash', icon: 'money', title: '매출과 남는 돈',
        note: '지난 1년 흐름 · 이번 달 상황',
        qs: ['이번 달 남는 돈이 얼마야?', '지난 1년 중 매출이 가장 좋았던 달은?', '현금이 가장 적게 남는 시기가 언제야?'] },
      { key: 'cost', icon: 'box', title: '지출 구조',
        note: '무엇에 얼마나 쓰는지',
        qs: ['식자재비 비중이 높은 편이야?', '이번 달에 평소보다 많이 나간 돈이 있어?', '고정비를 줄일 수 있는 항목이 뭐야?'] },
      { key: 'settle', icon: 'store', title: '정산과 입금',
        note: '아직 안 들어온 돈',
        qs: ['아직 안 들어온 정산금이 얼마야?', '입금이 늦어지고 있는 곳이 있어?', '카드사별 입금까지 며칠 걸려?'] },
      { key: 'plan', icon: 'bolt', title: '내가 세운 계획',
        note: '저장한 계획과 나비효과',
        qs: ['지금 목표로 삼은 계획이 안전해?', '직원을 채용하면 어떤 일이 이어져?', '장비 구입을 언제 하는 게 좋아?'] }
    ]],
    ['우리 동네 상권', '소상공인365 상권정보에서 가져온 값이에요.', [
      { key: 'market', icon: 'store', title: '상권 진단',
        note: '상권지도 · 간단분석 · 상세분석',
        api: ['상권지도', '간단분석', '상세분석'],
        qs: ['우리 가게가 있는 상권은 어떤 곳이야?', '망원1동 카페 상권을 자세히 분석해줘', '우리 상권에 어떤 업종이 많아?'] },
      { key: 'sales', icon: 'money', title: '동네 평균과 비교',
        note: '점포당 매출액 추이',
        api: ['점포당 매출액 추이'],
        qs: ['우리 매출이 동네 카페 평균보다 높아?', '망원동 카페 점포당 매출이 오르고 있어?', '내 매출 순위가 동네에서 어느 정도야?'] },
      { key: 'rival', icon: 'people', title: '경쟁 현황',
        note: '업소현황 · 업력현황 · 창업기상도',
        api: ['업소현황', '업력현황', '창업기상도'],
        qs: ['우리 동네에 카페가 몇 곳이야?', '이 동네 카페들은 얼마나 오래 버텨?', '지금 이 상권에 창업하기 좋은 시기야?'] },
      { key: 'channel', icon: 'megaphone', title: '배달과 온라인',
        note: '배달분석 · SNS 분석',
        api: ['배달분석', 'SNS 분석'],
        qs: ['우리 동네 배달 주문이 많은 편이야?', '배달앱에 입점하면 매출이 늘어날까?', '동네 카페들 SNS 반응은 어때?'] },
      { key: 'flow', icon: 'bolt', title: '유동인구와 행사',
        note: '테마상권 분석 · 관광 축제 정보',
        api: ['테마상권 분석', '관광 축제 정보'],
        qs: ['이번 달 근처에 행사가 있어?', '주말에 사람이 몰리는 시간대가 언제야?', '우리 상권은 어떤 테마 상권이야?'] }
    ]]
  ];

  /* 질문마다 준비된 답 — 근거와 함께 */
  const M = prototypeWindow.MARKET;
  const ASK_ANSWERS = {
    /* ── 내 가게 데이터 ── */
    '지난 1년 중 매출이 가장 좋았던 달은?': {
      src: ['앞서가게 데이터', 'POS 주문 · 계좌 거래'],
      body: '8월이 가장 좋았어요. 1,530만원이 들어왔고, 12월이 1,520만원으로 거의 같아요. 반대로 2월이 1,010만원으로 가장 낮았어요.',
      rows: [['8월', '+15,300,000원'], ['12월', '+15,200,000원'], ['2월', '+10,100,000원'], ['1년 월평균', '+12,880,000원']],
      next: ['현금이 가장 적게 남는 시기가 언제야?', '우리 매출이 동네 카페 평균보다 높아?']
    },
    '현금이 가장 적게 남는 시기가 언제야?': {
      src: ['앞서가게 데이터', 'POS 주문 · 계좌 거래'],
      body: '매달 25일 전후예요. 급여 250만원과 대출 상환 45만원이 같은 날 나가는데, 카드 정산은 그보다 열흘 앞선 10일에 들어와요. 지난 1년 동안 이 시기에 잔액이 세 번 300만원 아래로 내려갔어요.',
      rows: [['가장 적었던 날', '2026.01.26'], ['그때 잔액', '+1,240,000원'], ['25일에 나가는 돈', '-2,950,000원'], ['300만원 아래로 내려간 횟수', '3번']],
      next: ['고정비를 줄일 수 있는 항목이 뭐야?', '지금 목표로 삼은 계획이 안전해?']
    },
    '식자재비 비중이 높은 편이야?': {
      src: ['앞서가게 데이터', '소상공인365 · 상세분석'],
      body: '월평균 320만원으로 전체 지출의 38%예요. 월평균 매출 1,288만원에 대면 25%인데, 망원1동 카페 평균 24%보다 조금 높아요. 지난 3개월은 계속 오르고 있어요.',
      rows: [['식자재비', '-3,200,000원'], ['지출 중 비중', '38%'], ['월평균 매출 대비', '25%'], ['동네 평균', '24%']],
      next: ['고정비를 줄일 수 있는 항목이 뭐야?', '이번 달에 평소보다 많이 나간 돈이 있어?']
    },
    '이번 달에 평소보다 많이 나간 돈이 있어?': {
      src: ['앞서가게 데이터', '계좌 거래'],
      body: '두 건이 눈에 띄어요. 8월 26일 커피원두 도매 48만원은 평소 46만원과 비슷하지만 주 2회에서 3회로 늘었고, 8월 10일 김철수 출금 80만원은 아직 분류하지 못한 거래예요.',
      rows: [['식자재 대금', '-4,600,000원'], ['평소 이맘때', '-3,900,000원'], ['차이', '-700,000원'], ['분류 못 한 거래', '3건']],
      next: ['식자재비 비중이 높은 편이야?', '이번 달 남는 돈이 얼마야?']
    },
    '고정비를 줄일 수 있는 항목이 뭐야?': {
      src: ['앞서가게 데이터', '계좌 거래'],
      body: '매달 같은 날 같은 금액으로 나가는 돈이 663만원이에요. 이 중 임대료와 대출 상환은 계약에 묶여 바로 줄이기 어렵고, 공과금 38만원과 식자재 거래처는 조건을 바꿀 수 있는 여지가 있어요.',
      rows: [['임대료', '-1,800,000원'], ['인건비', '-2,500,000원'], ['대출 상환', '-450,000원'], ['공과금', '-380,000원']],
      next: ['현금이 가장 적게 남는 시기가 언제야?', '지금 목표로 삼은 계획이 안전해?']
    },
    '입금이 늦어지고 있는 곳이 있어?': {
      src: ['앞서가게 데이터', 'POS 정산 · 계좌 입금 대사'],
      body: 'KB카드 한 곳이 늦어요. 8월 11일 매출 40만원이 예정일보다 2일 지났는데 아직 통장에 없어요. 나머지 세 곳은 예정대로 들어올 예정이에요.',
      rows: [['KB카드', '+400,000원'], ['늦어진 날수', '2일'], ['신한카드', '8.28 예정'], ['배달의민족', '8.27 예정']],
      next: ['카드사별 입금까지 며칠 걸려?', '아직 안 들어온 정산금이 얼마야?']
    },
    '카드사별 입금까지 며칠 걸려?': {
      src: ['앞서가게 데이터', 'POS 정산 · 계좌 입금 대사'],
      body: '지난 1년 실제 입금일을 세어봤어요. 카드사는 영업일 기준 2–3일, 배달앱은 주 1회 수요일에 한꺼번에 들어와요. 그래서 주말 매출은 화요일이나 수요일에 통장에 닿아요.',
      rows: [['신한카드', '2영업일'], ['삼성카드', '2영업일'], ['KB카드', '3영업일'], ['배달의민족', '매주 수요일']],
      next: ['입금이 늦어지고 있는 곳이 있어?', '현금이 가장 적게 남는 시기가 언제야?']
    },
    '직원을 채용하면 어떤 일이 이어져?': {
      src: ['앞서가게 데이터', '소상공인365 · 상세분석'],
      body: '급여 280만원이 매달 나가고, 피크타임 주문을 더 받아 매출이 224만원 올라요. 재료비도 68만원 따라 오르니 첫 달은 124만원 마이너스, 3개월 뒤부터 42만원 플러스로 돌아서요.',
      rows: [['급여', '-2,800,000원'], ['매출 증가', '+2,240,000원'], ['재료비 증가', '-680,000원'], ['첫 달 합계', '-1,240,000원']],
      next: ['장비 구입을 언제 하는 게 좋아?', '지금 목표로 삼은 계획이 안전해?']
    },
    '장비 구입을 언제 하는 게 좋아?': {
      src: ['앞서가게 데이터', '저장한 계획'],
      body: '12월이 가장 안전해요. 500만원이 한 번에 나가니 매출이 높은 달에 붙이는 게 좋고, 급여가 나가는 25일과 겹치지 않게 초순에 두는 게 안전해요. 1월이나 2월에 두면 잔액이 300만원 아래로 내려가요.',
      rows: [['12월에 사면 가장 적은 잔액', '+7,600,000원'], ['1월에 사면', '+2,100,000원'], ['2월에 사면', '-400,000원'], ['원금 회수', '약 7개월']],
      next: ['직원을 채용하면 어떤 일이 이어져?', '지금 목표로 삼은 계획이 안전해?']
    },

    /* ── 우리 동네 상권 ── */
    '망원1동 카페 상권을 자세히 분석해줘': {
      src: ['소상공인365', '상세분석 · 업소현황'],
      body: '망원1동은 주거지 골목 상권이에요. 카페 ' + M.cafes + '곳이 있고 3년 넘게 버티는 가게가 ' + M.survive3 + '%로 마포구 평균과 비슷해요. 주말 오후에 매출이 몰리고, 평일 낮은 재택 근무 손님이 받쳐주는 구조예요.',
      rows: [['카페 점포 수', '84곳'], ['점포당 월평균 매출', '11,400,000원'], ['3년 이상 생존', '62%'], ['주 이용 시간', '주말 13–18시']],
      next: ['우리 매출이 동네 카페 평균보다 높아?', '이 동네 카페들은 얼마나 오래 버텨?']
    },
    '우리 상권에 어떤 업종이 많아?': {
      src: ['소상공인365', '업소현황 · 간단분석'],
      body: '음식점이 212곳으로 가장 많고 카페가 84곳으로 그다음이에요. 생활 서비스와 소매점이 뒤를 잇는 주거지형 구성이라, 출근길보다 저녁·주말 수요가 큰 동네예요.',
      rows: [['음식점', '212곳'], ['카페', '84곳'], ['생활 서비스', '61곳'], ['소매점', '48곳']],
      next: ['우리 동네에 카페가 몇 곳이야?', '망원1동 카페 상권을 자세히 분석해줘']
    },
    '망원동 카페 점포당 매출이 오르고 있어?': {
      src: ['소상공인365', '점포당 매출액 추이'],
      body: '1년 동안 6% 올랐어요. 지난해 3분기 1,075만원에서 올해 2분기 1,140만원까지 완만하게 오르는 중이에요. 다만 올해 1분기에 한 번 꺾였어요.',
      rows: [['2025 3분기', '10,750,000원'], ['2026 1분기', '10,320,000원'], ['2026 2분기', '11,400,000원'], ['1년 변화', '+6%']],
      next: ['우리 매출이 동네 카페 평균보다 높아?', '내 매출 순위가 동네에서 어느 정도야?']
    },
    '내 매출 순위가 동네에서 어느 정도야?': {
      src: ['앞서가게 데이터', '소상공인365 · 점포당 매출액 추이'],
      body: '망원1동 카페 84곳 가운데 상위 30% 안에 들어요. 내 월평균 매출 1,288만원이 동네 평균 1,140만원보다 13% 높아요. 상위 10%는 1,800만원대예요.',
      rows: [['내 월평균 매출', '12,880,000원'], ['동네 평균', '11,400,000원'], ['차이', '+13%'], ['내 위치', '상위 30%']],
      next: ['망원동 카페 점포당 매출이 오르고 있어?', '지난 1년 중 매출이 가장 좋았던 달은?']
    },
    '이 동네 카페들은 얼마나 오래 버텨?': {
      src: ['소상공인365', '업력현황'],
      body: '평균 업력이 3년 4개월이에요. 1년을 못 넘기는 곳이 18%, 3년을 넘기는 곳이 62%예요. 우리 가게는 문을 연 지 2년 3개월 됐어요.',
      rows: [['평균 업력', '3년 4개월'], ['1년 미만 폐업', '18%'], ['3년 이상 생존', '62%'], ['우리 가게', '2년 3개월']],
      next: ['지금 이 상권에 창업하기 좋은 시기야?', '망원1동 카페 상권을 자세히 분석해줘']
    },
    '지금 이 상권에 창업하기 좋은 시기야?': {
      src: ['소상공인365', '창업기상도'],
      body: '망원1동 카페 업종은 이번 분기 “보통”이에요. 점포 수가 1년 동안 ' + (M.open1y - M.close1y) + '곳 늘었지만 점포당 매출도 같이 올라서, 아직 포화라고 보긴 어려운 상태예요.',
      rows: [['창업기상도', '보통'], ['1년 점포 증감', '+' + (M.open1y - M.close1y) + '곳'], ['점포당 매출 변화', '+6%'], ['폐업률', '연 ' + Math.round(M.close1y / M.cafes * 100) + '%']],
      next: ['이 동네 카페들은 얼마나 오래 버텨?', '우리 상권에 어떤 업종이 많아?']
    },
    '배달앱에 입점하면 매출이 늘어날까?': {
      src: ['앞서가게 데이터', '소상공인365 · 배달분석'],
      body: '동네 카페 평균 배달 비중이 23%인데 우리는 20%예요. 지금 수준으로 올리면 매출이 216만원 늘고, 수수료 26만원과 포장재 14만원이 빠져서 176만원이 남아요. 다만 저녁 주문이 몰리면 홀 대기가 길어질 수 있어요.',
      rows: [['매출 증가', '+2,160,000원'], ['수수료', '-259,000원'], ['포장재', '-140,000원'], ['남는 돈', '+1,761,000원']],
      next: ['우리 동네 배달 주문이 많은 편이야?', '직원을 채용하면 어떤 일이 이어져?']
    },
    '동네 카페들 SNS 반응은 어때?': {
      src: ['소상공인365', 'SNS 분석'],
      body: '망원동 카페 언급은 지난 3개월 동안 12% 늘었어요. 가장 많이 붙는 말은 “조용한”, “작업하기 좋은”, “디저트”예요. 커피 맛보다 공간과 디저트로 찾아오는 동네라는 뜻이에요.',
      rows: [['3개월 언급 변화', '+12%'], ['많이 나온 말 1', '조용한'], ['많이 나온 말 2', '작업하기 좋은'], ['많이 나온 말 3', '디저트']],
      next: ['우리 동네 배달 주문이 많은 편이야?', '이번 달 근처에 행사가 있어?']
    },
    '주말에 사람이 몰리는 시간대가 언제야?': {
      src: ['앞서가게 데이터', '소상공인365 · 테마상권 분석'],
      body: '토·일 오후 1시에서 5시 사이가 가장 붐벼요. 이 네 시간에 주말 매출의 절반이 나와요. 평일은 오전 10–12시와 오후 2–4시로 두 번 나뉘어요.',
      rows: [['주말 피크', '13–17시'], ['그 시간 매출 비중', '51%'], ['평일 피크 1', '10–12시'], ['평일 피크 2', '14–16시']],
      next: ['직원을 채용하면 어떤 일이 이어져?', '이번 달 근처에 행사가 있어?']
    },
    '우리 상권은 어떤 테마 상권이야?': {
      src: ['소상공인365', '테마상권 분석'],
      body: '망원동은 “한강 산책 · 골목 카페” 테마 상권으로 분류돼요. 망원한강공원과 망원시장을 오가는 사람이 주말에 몰리고, 평일에는 인근 주거지 수요가 받쳐줘요.',
      rows: [['테마', '한강 산책 · 골목 카페'], ['주말 유동인구', '평일의 1.7배'], ['가까운 거점', '망원한강공원'], ['함께 묶인 상권', '연남 · 합정']],
      next: ['이번 달 근처에 행사가 있어?', '주말에 사람이 몰리는 시간대가 언제야?']
    },

    '우리 가게가 있는 상권은 어떤 곳이야?': {
      src: ['소상공인365', '상권지도 · 간단분석 · 상세분석'],
      body: '망원1동은 주거지에 붙은 골목 상권이에요. 오가는 사람보다 사는 사람이 많아서, 주말 낮과 저녁에 매출이 몰리는 편이에요. 카페 업종은 이 상권에서 음식점 다음으로 점포가 많아요.',
      rows: [['상권 유형', '골목상권'], ['주 이용 시간', '주말 13–18시'], ['카페 점포 수', '84곳'], ['업종 순위', '음식점 다음 2위']],
      next: ['우리 매출이 동네 카페 평균보다 높아?', '우리 동네에 카페가 몇 곳이야?']
    },
    '우리 동네 배달 주문이 많은 편이야?': {
      src: ['소상공인365', '배달분석 · SNS 분석'],
      body: '망원1동 카페의 배달 주문 비중은 매출의 18%로, 마포구 평균 23%보다 낮아요. 주거지 상권이라 저녁 시간대 주문이 몰리고, 커피보다 디저트 주문이 많은 동네예요.',
      rows: [['배달 매출 비중', '18%'], ['마포구 평균', '23%'], ['주문 많은 시간', '19–21시'], ['내 가게 배달 비중', '20%']],
      next: ['배달앱에 입점하면 매출이 늘어날까?', '아직 안 들어온 정산금이 얼마야?']
    },
    '이번 달 근처에 행사가 있어?': {
      src: ['소상공인365', '테마상권 분석 · 관광 축제 정보'],
      body: '9월에는 망원동 인근에서 두 개 행사가 열려요. 한강 야시장이 매주 금·토 저녁에, 홍대 걷고싶은거리 축제가 9월 셋째 주말에 있어요. 두 행사 모두 유동인구가 늘어나는 시기예요.',
      rows: [['한강 야시장', '매주 금 · 토 18시'], ['홍대 거리축제', '9월 19–21일'], ['예상 유동인구 증가', '+12%'], ['지난해 같은 주 매출', '+8%']],
      next: ['주말에 사람이 몰리는 시간대가 언제야?', '지난 1년 중 매출이 가장 좋았던 달은?']
    },
    '이번 달 남는 돈이 얼마야?': {
      src: ['앞서가게 데이터', 'POS 주문 · 계좌 거래'],
      body: '8월 1일부터 오늘까지 들어온 돈이 1,530만원, 나간 돈이 833만원이에요. 지금까지 697만원이 남았어요. 다만 25일에 급여와 대출 상환 295만원이 함께 빠지기 때문에, 월말 잔액은 400만원 안쪽으로 내려갈 거예요.',
      rows: [['들어온 돈', '+15,300,000원'], ['나간 돈', '-8,330,000원'], ['지금 남은 돈', '+6,970,000원']],
      next: ['현금이 가장 적게 남는 시기가 언제야?', '고정비를 줄일 수 있는 항목이 뭐야?']
    },
    '우리 매출이 동네 카페 평균보다 높아?': {
      src: ['소상공인365', '점포당 매출액 추이'],
      body: '망원1동 카페 업종의 점포당 월평균 매출은 1,140만원이에요. 사장님 가게는 월평균 1,288만원으로 13% 높아요. 다만 이 통계는 카드 결제 기준이라 현금 매출이 많은 가게는 실제보다 낮게 잡혀요.',
      rows: [['내 월평균 매출', '12,880,000원'], ['동네 카페 평균', '11,400,000원'], ['차이', '+13%'], ['내 위치', '상위 30%']],
      next: ['우리 동네에 카페가 몇 곳이야?', '망원동 카페 점포당 매출이 오르고 있어?']
    },
    '아직 안 들어온 정산금이 얼마야?': {
      src: ['앞서가게 데이터', 'POS 매출 ↔ 계좌 입금 대사'],
      body: '판 금액과 통장에 들어온 금액을 맞춰보니 418만원이 아직 안 들어왔어요. 이 중 KB카드 40만원은 예정일보다 2일 늦어지고 있어요.',
      rows: [['신한카드', '+1,240,000원'], ['배달의민족', '+1,680,000원'], ['KB카드 (지연)', '+400,000원']],
      next: ['입금이 늦어지고 있는 곳이 있어?', '카드사별 입금까지 며칠 걸려?']
    },
    '우리 동네에 카페가 몇 곳이야?': {
      src: ['소상공인365', '업소현황 · 업력현황'],
      body: '망원1동 반경 500m 안에 카페가 ' + M.cafes + '곳 있어요. 최근 1년 사이 ' + M.open1y + '곳이 새로 열고 ' + M.close1y + '곳이 문을 닫았어요. 3년 넘게 버틴 가게는 전체의 ' + M.survive3 + '%예요.',
      rows: [['카페 수', M.cafes + '곳'], ['1년 내 개업', M.open1y + '곳'], ['1년 내 폐업', M.close1y + '곳'], ['3년 이상 생존', M.survive3 + '%']],
      next: ['지금 이 상권에 창업하기 좋은 시기야?', '이 동네 카페들은 얼마나 오래 버텨?']
    },
    '지금 목표로 삼은 계획이 안전해?': {
      src: ['앞서가게 데이터', '목표 계획 · 최신 거래 반영'],
      body: '지금 목표로 삼은 계획은 가장 적게 남는 달에도 760만원이 남아서 잔액이 0원 아래로 내려가지는 않아요. 저장할 때 예측보다 369만원 늘었어요. 최근 매출이 예상보다 잘 들어온 게 반영됐어요.',
      rows: [['가장 적게 남는 달', '+7,600,000원'], ['잔액 0원 미만', '없음'], ['저장할 때와 차이', '+3,690,000원']],
      next: ['장비 구입을 언제 하는 게 좋아?', '직원을 채용하면 어떤 일이 이어져?']
    }
  };
  const ASK_FALLBACK = {
    src: ['앞서가게 데이터', '소상공인365 상권정보'],
    body: '내 가게 거래 기록과 소상공인365 상권정보를 함께 보고 답해드릴 수 있어요. 지금은 준비된 예시 답변만 보여드리고 있어요.',
    rows: null, next: ['이번 달 남는 돈이 얼마야?', '우리 매출이 동네 카페 평균보다 높아?']
  };

  prototypeWindow.AiChat = function AiChat() {
    const [msgs, setMsgs] = React.useState([]);
    const [text, setText] = React.useState('');
    const [typing, setTyping] = React.useState(false);
    const [page, setPage] = React.useState(0);
    const feedRef = React.useRef(null);
    const started = msgs.length > 0;

    const ask = q => {
      const query = (q || '').trim();
      if (!query || typing) return;
      setMsgs(m => [...m, { who: 'me', text: query }]);
      setText('');
      setTyping(true);
      setTimeout(() => {
        setMsgs(m => [...m, { who: 'ai', q: query, a: ASK_ANSWERS[query] || ASK_FALLBACK }]);
        setTyping(false);
      }, 1000);
    };
    React.useEffect(() => {
      const el = feedRef.current;
      if (el) el.scrollTop = el.scrollHeight;
    }, [msgs.length, typing]);

    const GROUPS = ASK_GROUPS;
    const pages = GROUPS.length;
    const [gTitle, gNote, gCats] = GROUPS[Math.min(page, pages - 1)];

    /* 앞서가게 마스코트 */
    const Face = () => (
      <span style={{
        width: 34, height: 34, flex: '0 0 auto', borderRadius: 17,
        display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
        background: 'var(--ink-900)', color: 'var(--white)',
        font: "400 15px/1 'Song Myung', var(--font-serif)"
      }}>앞</span>
    );

    const Bubble = ({ children, mine, wide }) => (
      <span style={{
        display: 'flex', gap: 10, alignItems: 'flex-start',
        justifyContent: mine ? 'flex-end' : 'flex-start',
        animation: 'lfRise .28s cubic-bezier(.22,.8,.2,1) both'
      }}>
        {mine ? null : <Face />}
        <span style={{
          maxWidth: wide ? 620 : 520, boxSizing: 'border-box',
          padding: mine ? '13px 16px' : '18px 20px',
          background: mine ? 'var(--ink-900)' : 'var(--ivory-100)',
          color: mine ? 'var(--white)' : 'var(--text-body)',
          display: 'flex', flexDirection: 'column', gap: 12
        }}>{children}</span>
      </span>
    );

    return (
      <div style={{ flex: 1, minWidth: 0, minHeight: 0, display: 'flex', flexDirection: 'column', gap: 16 }}>

        {/* 대화 영역 */}
        <div ref={feedRef} style={{
          flex: 1, minHeight: 0, maxHeight: 500, overflowY: 'auto', overflowX: 'hidden',
          display: 'flex', flexDirection: 'column', gap: 16, paddingRight: 6
        }}>
          {/* 첫 인사 + 무엇을 물어볼 수 있는지 */}
          <Bubble wide>
            <span style={{ display: 'flex', flexDirection: 'column', gap: 7 }}>
              <span style={{ font: '700 19px/1.5 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>
                안녕하세요, 앞서가게예요.
              </span>
              <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
                사장님 가게의 POS 주문과 계좌 거래, 그리고 소상공인365 상권 통계를 함께 보고 답해드려요.
                아래에서 궁금한 주제를 고르거나, 직접 물어보셔도 돼요.
              </span>
            </span>

            {/* 무엇을 근거로 답하는지 두 갈래로 */}
            <span style={{ display: 'flex', gap: 6 }}>
              {GROUPS.map(([t2], k) => {
                const on = k === page;
                return (
                  <button type="button" key={t2} onClick={() => setPage(k)} style={{
                    all: 'unset', cursor: 'pointer', flex: 1, textAlign: 'center', padding: '10px 0',
                    background: on ? 'var(--ink-900)' : 'var(--white)',
                    border: '1px solid ' + (on ? 'var(--ink-900)' : 'var(--line)'),
                    color: on ? 'var(--white)' : 'var(--text-muted)',
                    font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)',
                    transition: 'background .16s, color .16s'
                  }}>{t2}</button>
                );
              })}
            </span>

            <span style={{ font: 'var(--fw-regular) 11px/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>{gNote}</span>

            <span key={page} style={{
              display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8,
              animation: 'lfRise .26s cubic-bezier(.22,.8,.2,1) both'
            }}>
              {gCats.map(c => (
                <button type="button" key={c.key} onClick={() => ask(c.qs[0])} style={{
                  all: 'unset', cursor: 'pointer', boxSizing: 'border-box',
                  display: 'flex', flexDirection: 'column', gap: 8, padding: '15px 14px 13px',
                  background: 'var(--white)', border: '1px solid var(--line)'
                }}>
                  <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <span style={{ display: 'inline-flex', flex: '0 0 auto', color: 'var(--brand)' }}>{prototypeWindow.lineIcon(c.icon, 17)}</span>
                    <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.35 var(--font-ui)', color: 'var(--text-title)', textWrap: 'pretty' }}>{c.title}</span>
                  </span>
                  {c.api ? null : (
                    <span style={{ font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>{c.note}</span>
                  )}
                  {c.api ? (
                    <span style={{ display: 'flex', flexWrap: 'wrap', gap: 4, marginTop: 'auto' }}>
                      {c.api.map(t2 => (
                        <span key={t2} style={{
                          padding: '2px 6px', background: 'var(--ivory-100)',
                          font: 'var(--fw-bold) 9px/1.5 var(--font-ui)', color: 'var(--text-muted)', whiteSpace: 'nowrap'
                        }}>#{t2}</span>
                      ))}
                    </span>
                  ) : null}
                </button>
              ))}
            </span>

            <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--ink-300)' }}>오후 3:26</span>
          </Bubble>

          {/* 주고받은 대화 */}
          {msgs.map((m, k) => m.who === 'me' ? (
            <Bubble key={k} mine>
              <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.5 var(--font-ui)' }}>{m.text}</span>
            </Bubble>
          ) : (
            <Bubble key={k} wide>
              <span style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
                {(m.a.src || []).map(t => (
                  <span key={t} style={{
                    padding: '3px 8px', background: 'var(--white)', border: '1px solid var(--line)',
                    font: 'var(--fw-bold) 10px/1.5 var(--font-ui)', color: 'var(--text-muted)'
                  }}>{t}</span>
                ))}
              </span>
              <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.8 var(--font-ui)', color: 'var(--text-body)', textWrap: 'pretty' }}>{m.a.body}</span>

              {m.a.rows ? (
                <span style={{ display: 'flex', flexDirection: 'column', background: 'var(--white)', border: '1px solid var(--line)' }}>
                  {m.a.rows.map(([kk, vv], ri) => (
                    <span key={kk} style={{
                      display: 'flex', alignItems: 'baseline', gap: 12, padding: '11px 14px',
                      borderTop: ri ? '1px solid var(--line-soft)' : 'none'
                    }}>
                      <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-regular) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>{kk}</span>
                      <span style={{
                        font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-num)', fontVariantNumeric: 'tabular-nums', whiteSpace: 'nowrap',
                        color: String(vv).startsWith('+') ? '#0E7A50' : String(vv).startsWith('-') ? '#D92D20' : 'var(--text-title)'
                      }}>{vv}</span>
                    </span>
                  ))}
                </span>
              ) : null}

              {m.a.next && m.a.next.length ? (
                <span style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                  <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>이어서 물어보기</span>
                  <span style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
                    {m.a.next.map(q => (
                      <button type="button" key={q} onClick={() => ask(q)} style={{
                        all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8,
                        padding: '11px 14px', background: 'var(--white)', border: '1px solid var(--line-strong)',
                        font: 'var(--fw-bold) var(--fs-xs)/1.4 var(--font-ui)', color: 'var(--text-title)'
                      }}>
                        <span style={{ flex: 1, minWidth: 0 }}>{q}</span>
                        <span style={{ color: 'var(--brand)', font: 'var(--fw-bold) 12px/1 var(--font-ui)' }}>›</span>
                      </button>
                    ))}
                  </span>
                </span>
              ) : null}

              <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--ink-300)' }}>방금 전</span>
            </Bubble>
          ))}

          {typing ? (
            <Bubble>
              <span style={{ display: 'flex', alignItems: 'center', gap: 6, padding: '2px 0' }}>
                {[0, 1, 2].map(k => (
                  <span key={k} style={{
                    width: 6, height: 6, borderRadius: 3, background: 'var(--ink-300)',
                    animation: 'lfPulse 1s ease-in-out ' + (k * 0.16) + 's infinite'
                  }} />
                ))}
              </span>
            </Bubble>
          ) : null}
        </div>

        {/* 입력 */}
        <div style={{ flex: '0 0 auto', display: 'flex', flexDirection: 'column', gap: 8 }}>
          <div style={{ display: 'flex', gap: 8 }}>
            <input value={text} onChange={e => setText(e.target.value)}
              onKeyDown={e => { if (e.key === 'Enter') ask(text); }}
              placeholder="예: 이번 달 남는 돈이 얼마야?"
              style={{
                all: 'unset', boxSizing: 'border-box', flex: 1, padding: '15px 18px',
                background: 'var(--white)', border: '1px solid var(--line-strong)',
                font: 'var(--fw-regular) var(--fs-body)/1.4 var(--font-ui)', color: 'var(--text-title)'
              }} />
            <Button variant="primary" size="lg" disabled={!text.trim() || typing} onClick={() => ask(text)}>물어보기</Button>
            {started ? (
              <Button variant="secondary" size="lg" onClick={() => { setMsgs([]); setText(''); }}>대화 지우기</Button>
            ) : null}
          </div>
          <span style={{ font: 'var(--fw-regular) 11px/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
            AI에게는 계좌번호 없이 요약만 전달해요. 상권 통계는 소상공인365 자료라 실제 내 가게와 다를 수 있어요.
          </span>
        </div>
      </div>
    );
  };

  prototypeWindow.MyPage = function MyPage({ onBack, onAlerts }) {
    const [tab, setTab] = React.useState('연결');
    const [shop, setShop] = React.useState(0);
    const SHOPS = [prototypeWindow.SHOP.name, prototypeWindow.SHOP.branch];
    const TABS = ['연결', '알림', '계정'];

    const Head = ({ title, note, right }) => (
      <span style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
        <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 4 }}>
          <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>{title}</span>
          {note ? <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span> : null}
        </span>
        {right}
      </span>
    );

    const Line = ({ icon, label, note, value, tone, action, onAction }) => (
      <span style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '15px 2px', borderTop: '1px solid var(--line-soft)' }}>
        {icon ? <span style={{ display: 'inline-flex', flex: '0 0 auto', color: 'var(--text-muted)' }}>{prototypeWindow.lineIcon(icon, 17)}</span> : null}
        <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
          <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.35 var(--font-ui)', color: 'var(--text-title)' }}>{label}</span>
          {note ? <span style={{ font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span> : null}
        </span>
        {value ? (
          <span style={{
            font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', whiteSpace: 'nowrap',
            color: tone === 'ok' ? 'var(--money-in)' : tone === 'warn' ? 'var(--brand)' : 'var(--text-muted)'
          }}>{value}</span>
        ) : null}
        {action ? (
          <button type="button" onClick={onAction} style={{
            all: 'unset', cursor: 'pointer', flex: '0 0 auto', padding: '6px 11px',
            border: '1px solid var(--line-strong)',
            font: 'var(--fw-bold) 11px/1.4 var(--font-ui)', color: 'var(--text-body)'
          }}>{action}</button>
        ) : null}
      </span>
    );

    const Toggle = ({ label, note, on }) => {
      const [v, setV] = React.useState(on);
      return (
        <span style={{ display: 'flex', alignItems: 'center', gap: 12, padding: '15px 2px', borderTop: '1px solid var(--line-soft)' }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
            <span style={{ font: 'var(--fw-bold) var(--fs-sm)/1.35 var(--font-ui)', color: 'var(--text-title)' }}>{label}</span>
            {note ? <span style={{ font: 'var(--fw-regular) 11px/1.5 var(--font-ui)', color: 'var(--text-muted)' }}>{note}</span> : null}
          </span>
          <button type="button" onClick={() => setV(!v)} aria-label={label} style={{
            all: 'unset', cursor: 'pointer', flex: '0 0 auto',
            width: 42, height: 24, borderRadius: 12, boxSizing: 'border-box', padding: 3,
            background: v ? 'var(--ink-900)' : 'var(--line-strong)',
            display: 'inline-flex', alignItems: 'center', justifyContent: v ? 'flex-end' : 'flex-start',
            transition: 'background .18s'
          }}>
            <span style={{ width: 18, height: 18, borderRadius: 9, background: 'var(--white)' }} />
          </button>
        </span>
      );
    };

    return (
      <prototypeWindow.Page gap={26} bodyStyle={{ paddingTop: 26 }} header={<>
        <prototypeWindow.Wordmark size={26} />
        <span style={{ flex: 1 }} />
        <button type="button" onClick={onBack} style={{
          all: 'unset', cursor: 'pointer', font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
        }}>대시보드로</button>
      </>}>

        {/* 사장님 · 가게 고르기 */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 26, paddingBottom: 24, borderBottom: '1px solid var(--line)' }}>
          <span style={{
            width: 56, height: 56, flex: '0 0 auto', borderRadius: 28,
            display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
            background: 'var(--ink-900)', color: 'var(--white)',
            font: "400 22px/1 'Song Myung', var(--font-serif)"
          }}>김</span>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 5 }}>
            <span style={{ font: '700 24px/1.3 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em' }}>{prototypeWindow.SHOP.owner} 사장님</span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
              chulsoo.kim@example.com · 010-1234-5678
            </span>
          </span>

          <span style={{ flex: '0 0 auto', display: 'flex', flexDirection: 'column', gap: 7, alignItems: 'flex-end' }}>
            <span style={{ font: 'var(--fw-regular) 11px/1 var(--font-ui)', color: 'var(--text-muted)' }}>지금 보고 있는 가게</span>
            <span style={{ display: 'flex', background: 'var(--ivory-100)', padding: 3 }}>
              {SHOPS.map((n, k) => {
                const on = shop === k;
                return (
                  <button type="button" key={n} onClick={() => setShop(k)} style={{
                    all: 'unset', cursor: 'pointer', padding: '9px 18px',
                    background: on ? 'var(--ink-900)' : 'transparent',
                    color: on ? 'var(--white)' : 'var(--text-muted)',
                    font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)',
                    transition: 'background .16s, color .16s'
                  }}>{n}</button>
                );
              })}
            </span>
          </span>
        </div>

        {/* 탭 */}
        <div style={{ display: 'flex', gap: 30 }}>
          {TABS.map(t => {
            const on = tab === t;
            return (
              <button type="button" key={t} onClick={() => setTab(t)} style={{
                all: 'unset', cursor: 'pointer', position: 'relative', padding: '0 0 12px',
                font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)',
                color: on ? 'var(--brand)' : 'var(--text-muted)', transition: 'color .22s'
              }}>
                {t}
                <span style={{
                  position: 'absolute', left: 0, right: 0, bottom: 0, height: 2, background: 'var(--brand)',
                  transformOrigin: 'left center', transform: on ? 'scaleX(1)' : 'scaleX(0)', opacity: on ? 1 : 0,
                  transition: 'transform .32s cubic-bezier(.2,.8,.2,1), opacity .24s'
                }} />
              </button>
            );
          })}
        </div>

        {tab === '연결' ? (
          <div key="conn" style={{
            display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 44, alignItems: 'start',
            animation: 'lfRise .28s cubic-bezier(.22,.8,.2,1) both'
          }}>
            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="카드 단말기"
                right={<span style={{ font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--money-in)' }}>연결됨</span>} />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                <Line icon="store" label={'토스 POS · ' + SHOPS[shop]} note={'매장 ID ' + prototypeWindow.SHOP.id + ' · 사업자등록번호 ' + prototypeWindow.SHOP.biz} action="연결 끊기" />
                <Line icon="chart" label="마지막으로 받아온 시각" note="주문 · 결제수단 · 취소 · 영업시간" value="오늘 14:03" action="지금 받기" />
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>
            </span>

            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="계좌" note="잔액과 입출금 내역만 읽어요. 돈을 옮기는 권한은 없어요."
                right={<Button variant="secondary" size="sm">계좌 추가</Button>} />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                <Line icon="money" label="신한은행 110-***-****21" note="입출금 · 주 계좌" value="연결됨" tone="ok" action="해제" />
                <Line icon="money" label="국민은행 817-**-****-903" note="입출금 · 보조 계좌" value="연결됨" tone="ok" action="해제" />
                <Line icon="money" label="카카오뱅크 3333-**-*****71" note="전에 연결했던 계좌예요" value="재동의 필요" tone="warn" action="다시 연결" />
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>
            </span>

            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="로그인 수단" note="한 계정에 여러 방법으로 들어올 수 있어요." />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                <Line icon="money" label="이메일" note="chulsoo.kim@example.com" value="사용 중" tone="ok" action="비밀번호 바꾸기" />
                <Line icon="people" label="카카오" note="kakao_8842****" value="연결됨" tone="ok" action="해제" />
                <Line icon="people" label="토스" note="연결하면 토스로도 로그인할 수 있어요" action="연결" />
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>
            </span>

            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="지키고 싶은 잔액" note="이 금액보다 내려가면 알려드려요." />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                <Line icon="money" label="최소 유지 잔액" note="시뮬레이션 기준선으로도 쓰여요" value="3,000,000원" action="바꾸기" />
                <Line icon="lock" label="본인인증" note={'휴대폰 인증 · 2026.08.24'} value="확인됨" tone="ok" />
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>
            </span>
          </div>
        ) : tab === '알림' ? (
          <div key="alert" style={{
            display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 44, alignItems: 'start',
            animation: 'lfRise .28s cubic-bezier(.22,.8,.2,1) both'
          }}>
            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="어떤 걸 알려드릴까요"
                right={<button type="button" onClick={onAlerts} style={{
                  all: 'unset', cursor: 'pointer', font: 'var(--fw-bold) 11px/1 var(--font-ui)', color: 'var(--brand)'
                }}>지금 알림 보기 ›</button>} />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                <Toggle label="현금이 부족해질 것 같을 때" note="지키고 싶은 잔액보다 내려갈 때" on />
                <Toggle label="매출이 평소와 크게 다를 때" note="4주 평균에서 15% 이상 벌어질 때" on />
                <Toggle label="정산금이 늦게 들어올 때" note="예정일보다 2일 넘게 지날 때" on />
                <Toggle label="큰 지출이 갑자기 생길 때" note="평소 지출의 3배가 넘을 때" />
                <Toggle label="저장한 계획이 위험해질 때" note="새 거래를 넣고 다시 계산했을 때" on />
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>
            </span>

            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="어떻게 받을까요" />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                <Toggle label="앱 알림" note="앞서가게 화면 위쪽 알림" on />
                <Toggle label="카카오 알림톡" note="010-1234-5678" on />
                <Toggle label="이메일" note="chulsoo.kim@example.com" />
                <Line label="같은 알림 다시 안 보내기" note="같은 종류는 정해둔 시간만큼 쉬어요" value="24시간" action="바꾸기" />
                <Line label="주간 요약 보내기" note="매주 월요일 아침 9시" value="켜짐" tone="ok" action="시간 바꾸기" />
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>
            </span>
          </div>
        ) : (
          <div key="acc" style={{
            display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 44, alignItems: 'start',
            animation: 'lfRise .28s cubic-bezier(.22,.8,.2,1) both'
          }}>
            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="내 자료" note="앞서가게에 모인 거래 기록이에요." />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                <Line icon="chart" label="쌓인 거래" note="2025.09.01 – 2026.08.31" value="3,182건" />
                <Line icon="box" label="자료 내려받기" note="엑셀 파일로 받을 수 있어요" action="내려받기" />
                <Line icon="lock" label="AI에게 보내는 자료" note="계좌번호 없이 요약만 보내요" value="요약만" tone="ok" action="자세히" />
                <Line icon="lock" label="들어온 기록" note="마지막 로그인 오늘 09:12 · 서울" action="보기" />
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>
              <span style={{ display: 'flex', gap: 8, paddingTop: 4 }}>
                <Button variant="secondary" size="lg">로그아웃</Button>
                <button type="button" style={{
                  all: 'unset', cursor: 'pointer', padding: '11px 18px', border: '1px solid var(--line)',
                  font: 'var(--fw-bold) var(--fs-sm)/1 var(--font-ui)', color: '#D92D20'
                }}>계정 지우기</button>
              </span>
            </span>

            <span style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              <Head title="내 가게" note="가게마다 따로 분석해드려요."
                right={<Button variant="secondary" size="sm">가게 추가</Button>} />
              <span style={{ display: 'flex', flexDirection: 'column' }}>
                {SHOPS.map((n, k) => (
                  <Line key={n} icon="store" label={n}
                    note={k === 0 ? prototypeWindow.SHOP.addr : prototypeWindow.SHOP.branchAddr}
                    value={shop === k ? '보는 중' : null} tone={shop === k ? 'ok' : null}
                    action={shop === k ? null : '이 가게 보기'} onAction={() => setShop(k)} />
                ))}
                <span style={{ borderTop: '1px solid var(--line)' }} />
              </span>

              <span style={{ display: 'flex', flexDirection: 'column', gap: 12, paddingTop: 14 }}>
                <Head title="함께 쓰는 사람" note="가게 자료를 함께 볼 사람을 초대할 수 있어요."
                  right={<Button variant="secondary" size="sm">사람 초대</Button>} />
                <span style={{ display: 'flex', flexDirection: 'column' }}>
                  <Line icon="people" label={prototypeWindow.SHOP.owner} note="대표 · 모두 볼 수 있어요" value="나" />
                  <Line icon="people" label="박OO" note="직원 · 매출만 볼 수 있어요" action="권한 바꾸기" />
                  <span style={{ borderTop: '1px solid var(--line)' }} />
                </span>
              </span>
            </span>
          </div>
        )}
      </prototypeWindow.Page>
    );
  };

  prototypeWindow.Dashboard = function Dashboard({ onCreate, onScenario, applied }) {
    const d = prototypeWindow.LF_DATA;
    const has = !!applied;
    /* 달별 계획 — 양옆 화살표로 넘겨봅니다 */
    const PLAN_MONTHS = [
      { m: '1월', bal: 1000, plans: [] },
      { m: '2월', bal: 1080, plans: [['가격 인상', '+76만원']] },
      { m: '3월', bal: 1110, plans: [] },
      { m: '4월', bal: 1150, plans: [['광고비 집행', '-100만원'], ['신규 고객 유입', '+180만원']] },
      { m: '5월', bal: 1120, plans: [] },
      { m: '6월', bal: 1220, plans: [['신메뉴 출시', '-80만원']] },
      { m: '7월', bal: 1140, plans: [] },
      { m: '8월', bal: 1230, plans: [['대출 상환', '-300만원']] },
      { m: '9월', bal: 930, plans: [] },
      { m: '10월', bal: 1010, plans: [] },
      { m: '11월', bal: 770, plans: [['직원 1명 채용', '-280만원']] },
      { m: '12월', bal: 620, plans: [['그라인더 교체', '-500만원'], ['연말 매출 증가', '+240만원']] }
    ];
    /* 계획을 알림처럼 시간 순으로 늘어놓습니다 */
    const PLAN_EVENTS = PLAN_MONTHS.flatMap(p => p.plans.map(([t, v]) => ({ m: p.m, t, v, bal: p.bal })));
    const [mi, setMi] = React.useState(10);
    const [auto, setAuto] = React.useState(true);
    React.useEffect(() => {
      if (!auto) return;
      const t = setInterval(() => setMi(v => (v + 1) % 12), 2600);
      return () => clearInterval(t);
    }, [auto]);
    const pm = PLAN_MONTHS[mi];

    return (
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 34 }}>

        {/* 한 줄 결론 */}
        <div style={{ display: 'flex', alignItems: 'flex-start', gap: 64 }}>
          <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 10 }}>
            <span style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <span style={{ width: 5, height: 5, borderRadius: 3, background: 'var(--brand)' }} />
              <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: 'var(--brand)', letterSpacing: '.04em' }}>
                {has ? prototypeWindow.withParticle(prototypeWindow.ACTIVE_PLAN, ['을', '를']) + ' 적용했을 때' : '지금 흐름 그대로 갔을 때'}
              </span>
            </span>
            <span style={{ font: '700 26px/1.5 var(--font-ui)', color: 'var(--text-title)', letterSpacing: '-.01em', textWrap: 'pretty' }}>
              {has
                ? '앞으로 1년, 돈이 모자라는 달 없이 버틸 수 있어요.'
                : '앞으로 1년 중 2개월은 통장이 마이너스로 내려가요.'}
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-sm)/1.75 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
              {has
                ? (function () { const st = prototypeWindow.activePlanStats(); return '가장 적게 남는 달에도 ' + st.low.toLocaleString() + '만원이 남아요. 지금 그대로 두는 것보다 ' + (st.end - 1160).toLocaleString() + '만원 나아요.'; })()
                : '내년 1월과 2월이 문제예요. 매출은 줄고 고정비는 그대로라 1월 26일에 124만원이 부족해집니다.'}
            </span>
            {has ? (
              <span style={{ display: 'flex', gap: 8, paddingTop: 6, justifyContent: 'flex-end' }}>
                <Button variant="secondary" size="lg" onClick={onScenario}>계획 수정하기</Button>
                <Button variant="primary" size="lg" trailing="›" onClick={onCreate}>다른 계획 만들기</Button>
              </span>
            ) : null}
            {has ? (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14, paddingTop: 30 }}>
            <span style={{ display: 'flex', alignItems: 'flex-end', gap: 12 }}>
              <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
                <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>지난 1년과 앞으로 1년, 나란히 보기</span>
                <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
회색은 지난 1년 실제 기록이고, 검정은 이 계획을 적용했을 때의 앞으로 1년 예상이에요.
                </span>
              </span>
              <span style={{ display: 'flex', gap: 16, font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>
                <span style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                  <span style={{ width: 14, height: 2, background: 'var(--ink-300)' }} />지난 1년 실적
                </span>
                <span style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                  <span style={{ width: 14, height: 2, background: 'var(--ink-900)' }} />계획 적용 · 앞으로 1년 예상
                </span>
              </span>
            </span>
            <LineChart height={221} unit="만원" labels={d.months}
              series={[{ name: '지난 1년 실적', color: 'var(--ink-300)', values: d.baselineM },
                       { name: '계획 적용 · 앞으로 1년 예상', color: 'var(--ink-900)', values: d.planM }]} />
          </div>
            ) : null}

          </span>
          {has ? (
            <span style={{ flex: '0 0 auto', width: 336, display: 'flex', flexDirection: 'column', gap: 14 }}>
              <span style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                <span style={{ width: 5, height: 5, borderRadius: 3, background: 'var(--brand)', flex: '0 0 auto' }} />
                <span style={{ font: 'var(--fw-bold) 12px/1 var(--font-ui)', color: 'var(--brand)', letterSpacing: '.04em', whiteSpace: 'nowrap' }}>맞춤 계획 일정</span>
                <span style={{ flex: 1, height: 1, background: 'var(--line)' }} />
                <span style={{ font: 'var(--fw-regular) 10px/1 var(--font-ui)', color: 'var(--text-muted)' }}>{PLAN_EVENTS.length}건</span>
              </span>

              {/* 알림처럼 위에서 아래로 흐르는 일정 */}
              <span style={{ display: 'flex', flexDirection: 'column', flex: 1, minHeight: 0, maxHeight: 464, overflowY: 'auto', overflowX: 'hidden', paddingRight: 6 }}>
                {PLAN_EVENTS.map((e, k) => {
                  const next = k === 0;
                  const plus = e.v.startsWith('+');
                  return (
                    <span key={e.m + e.t} style={{ display: 'flex', gap: 12 }}>
                      <span style={{ width: 10, flex: '0 0 auto', display: 'flex', flexDirection: 'column', alignItems: 'center' }}>
                        <span style={{
                          width: next ? 10 : 6, height: next ? 10 : 6, marginTop: next ? 6 : 8, borderRadius: 6, flex: '0 0 auto',
                          background: next ? 'var(--brand)' : 'var(--ink-300)'
                        }} />
                        {k < PLAN_EVENTS.length - 1 ? (
                          <span style={{ width: 1, flex: 1, minHeight: 26, background: 'var(--line)' }} />
                        ) : null}
                      </span>
                      <span style={{
                        flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3,
                        paddingBottom: k < PLAN_EVENTS.length - 1 ? 16 : 0
                      }}>
                        <span style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
                          <span style={{
                            font: 'var(--fw-bold) 11px/1.3 var(--font-num)',
                            color: next ? 'var(--brand)' : 'var(--text-muted)'
                          }}>{e.m}</span>
                          {next ? (
                            <span style={{ font: 'var(--fw-bold) 10px/1.3 var(--font-ui)', color: 'var(--brand)' }}>다음 일정</span>
                          ) : null}
                        </span>
                        <span style={{ display: 'flex', alignItems: 'baseline', gap: 10 }}>
                          <span style={{
                            flex: 1, minWidth: 0, font: 'var(--fw-bold) var(--fs-sm)/1.4 var(--font-ui)',
                            color: next ? 'var(--text-title)' : 'var(--text-body)'
                          }}>{e.t}</span>
                          <span style={{
                            font: 'var(--fw-bold) var(--fs-sm)/1.3 var(--font-num)', whiteSpace: 'nowrap',
                            fontVariantNumeric: 'tabular-nums',
                            color: plus ? '#0E7A50' : '#D92D20'
                          }}>{e.v}</span>
                        </span>
                        <span style={{ font: 'var(--fw-regular) 10px/1.4 var(--font-ui)', color: 'var(--text-muted)' }}>
                          그 달 남는 돈 {e.bal.toLocaleString()}만원
                        </span>
                      </span>
                    </span>
                  );
                })}
              </span>

            </span>
          ) : (
            <span style={{ flex: '0 0 auto', display: 'flex', flexDirection: 'column', gap: 12, width: 260 }}>
              {[
                ['가장 적은 잔액', '-1,240,000원', '#D92D20'],
                ['돈이 모자라는 달', '2개월', '#D92D20']
              ].map(([k, v, c]) => (
                <span key={k} style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                  <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>{k}</span>
                  <span style={{ font: '700 26px/1.15 var(--font-num)', color: c, fontVariantNumeric: 'tabular-nums' }}>{v}</span>
                </span>
              ))}
            </span>
          )}
        </div>

        {/* 지난 1년 실적 — 계획이 없을 때만 */}
        {has ? null : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
          <span style={{ display: 'flex', alignItems: 'baseline', gap: 12 }}>
            <span style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column', gap: 3 }}>
              <span style={{ font: 'var(--fw-bold) var(--fs-h4)/1.3 var(--font-ui)', color: 'var(--text-title)' }}>지난 1년, 실제로 남은 돈</span>
              <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.6 var(--font-ui)', color: 'var(--text-muted)' }}>
                {has ? '예측이 아니라 실제 기록이에요. 아래 계획은 이 흐름을 바탕으로 계산했어요.' : '예측이 아니라 실제 기록이에요. 이 흐름이 그대로 이어진다고 보고 계산했어요.'}
              </span>
            </span>
            <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)' }}>단위: 만원</span>
          </span>
          <LineChart height={200} unit="만원" labels={d.months}
            series={[{ name: '실제 남은 돈', color: 'var(--ink-900)', values: d.baselineM }]} />
        </div>
        )}


        {/* 다음 행동 — 계획이 없을 때만 아래에 둡니다 */}
        {has ? null : (
          <div style={{ display: 'flex', alignItems: 'center', gap: 20, paddingTop: 4 }}>
            <span style={{ flex: 1, minWidth: 0, font: 'var(--fw-regular) var(--fs-sm)/1.7 var(--font-ui)', color: 'var(--text-muted)', textWrap: 'pretty' }}>
              채용·장비 구입 같은 계획을 넣으면 1년이 어떻게 달라지는지 미리 볼 수 있어요.
            </span>
            <Button variant="primary" size="lg" trailing="›" onClick={onCreate}>계획 만들어보기</Button>
          </div>
        )}
      </div>
    );
  };
})();

