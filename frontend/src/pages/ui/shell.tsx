// @ts-nocheck -- mechanically preserved v7 screen behavior; typed at the app boundary.
/* eslint-disable */
import React from 'react'
import { A, DS, prototypeWindow } from '@/shared/lib/prototype-runtime'
const LFASSET = A;
prototypeWindow.pxIcon = (name, size = 16) => (
  <img src={A('icon-' + name + '.png')} width={size} height={size} alt="" style={{ imageRendering: 'pixelated' }} />
);

prototypeWindow.Shell = function Shell({ step, onStep, bubble, children, steps = true, column = false, kpis, onAlerts, onMypage, nav, onNav, account = true, subnav, subValue, onSub }) {
  const { Topbar, KpiChip, StepBar, SpeechBubble } = DS;
  const D = prototypeWindow.LF_DATA;
  const SHOPS = ['망원동 커피클럽', '연남점'];
  const [shop, setShop] = React.useState(0);
  const [shopOpen, setShopOpen] = React.useState(false);
  const [alertOpen, setAlertOpen] = React.useState(false);
  const [read, setRead] = React.useState({});
  const unread = prototypeWindow.LF_DATA.notifications.filter(n => (read[n.id] != null ? read[n.id] : n.read) === false).length;
  const markRead = id => setRead(r => ({ ...r, [id]: true }));
  const markAll = () => setRead(Object.fromEntries(prototypeWindow.LF_DATA.notifications.map(n => [n.id, true])));
  return (
    <div className="prototype-shell" style={{ width: '100%', minWidth: 1280, minHeight: 'var(--app-h, 100vh)', background: 'var(--bg-app)', boxSizing: 'border-box', display: 'flex', flexDirection: 'column' }}>
      <Topbar
        logo={<prototypeWindow.Wordmark size={26} />}
        center={nav ? <span className="prototype-primary-nav" style={{ display: 'flex', alignItems: 'center', gap: 36 }}>
          {[['내 가게 진단', 'diagnose'], ['시뮬레이션 대시보드', 'sim'], ['AI에게 물어보기', 'ai']].map(([label, key]) => {
            const on = nav === key;
            return (
              <button type="button" key={key} aria-current={on ? 'page' : undefined} onClick={() => onNav && onNav(key)} style={{
                all: 'unset', cursor: 'pointer', position: 'relative', padding: '3px 0',
                font: 'var(--fw-bold) var(--fs-body)/1.4 var(--font-ui)',
                color: on ? 'var(--brand)' : 'var(--text-muted)'
              }}>{label}</button>
            );
          })}
        </span> : null}
        utility={account ? <span style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
          <span style={{ position: 'relative' }}>
            <button type="button" onClick={() => setShopOpen(v => !v)} style={{
              all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 6,
              font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-body)'
            }}>
              {SHOPS[shop]}
              <span style={{
                font: '400 9px/1 var(--font-ui)', color: 'var(--text-muted)',
                transform: shopOpen ? 'rotate(180deg)' : 'none', transition: 'transform .18s'
              }}>▼</span>
            </button>
            {shopOpen ? (
              <span style={{
                position: 'absolute', top: 'calc(100% + 9px)', left: -12, zIndex: 40, minWidth: 168,
                display: 'flex', flexDirection: 'column',
                background: 'var(--white)', border: '1px solid var(--line-strong)',
                animation: 'lfCollapse .16s cubic-bezier(.2,.8,.2,1) both'
              }}>
                {SHOPS.map((name, k) => (
                  <button type="button" key={name} onClick={() => { setShop(k); setShopOpen(false); }} style={{
                    all: 'unset', cursor: 'pointer', display: 'flex', alignItems: 'center', gap: 8,
                    padding: '10px 13px', borderTop: k ? '1px solid var(--line-soft)' : 'none',
                    font: 'var(--fw-' + (k === shop ? 'bold' : 'regular') + ') var(--fs-xs)/1.3 var(--font-ui)',
                    color: k === shop ? 'var(--text-title)' : 'var(--text-muted)'
                  }}>
                    <span style={{ width: 10, font: 'var(--fw-bold) 10px/1 var(--font-ui)', color: 'var(--brand)' }}>{k === shop ? '✓' : ''}</span>
                    {name}
                  </button>
                ))}
              </span>
            ) : null}
          </span>
          <span style={{ width: 1, height: 11, background: 'var(--line)' }} />
          <span style={{ position: 'relative' }}>
            <button type="button" onClick={() => setAlertOpen(v => !v)} style={{
              all: 'unset', cursor: 'pointer', display: 'inline-flex', alignItems: 'center', gap: 5,
              font: 'var(--fw-' + (alertOpen ? 'bold' : 'regular') + ') var(--fs-xs)/1 var(--font-ui)',
              color: alertOpen ? 'var(--text-title)' : 'var(--text-muted)'
            }}>
              알림
              {unread ? (
                <span style={{
                  minWidth: 15, height: 15, padding: '0 4px', boxSizing: 'border-box', borderRadius: 8,
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  background: 'var(--brand)', color: 'var(--white)', font: 'var(--fw-bold) 9px/1 var(--font-num)'
                }}>{unread}</span>
              ) : null}
            </button>
            {alertOpen ? (
              <prototypeWindow.AlertPanel onDetail={onAlerts} onClose={() => setAlertOpen(false)} read={read} onRead={markRead} onReadAll={markAll} />
            ) : null}
          </span>
          <button type="button" onClick={onMypage} style={{
            all: 'unset', cursor: 'pointer',
            font: 'var(--fw-regular) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-muted)'
          }}>마이페이지</button>
        </span> : null}
      />
      {kpis ? (
        <div style={{
          display: 'flex', alignItems: 'center', gap: 28, padding: '18px 48px 0'
        }}>
          {kpis}
        </div>
      ) : null}
      {subnav ? (
        <div className="prototype-subnav" style={{ display: 'flex', gap: 30, padding: '26px 48px 0' }}>
          {subnav.map(([label, key, badge]) => {
            const on = subValue === key;
            return (
              <button type="button" key={key} aria-current={on ? 'page' : undefined} onClick={() => onSub && onSub(key)} style={{
                all: 'unset', cursor: 'pointer', position: 'relative',
                display: 'flex', alignItems: 'center', gap: 6, padding: '0 0 12px',
                font: 'var(--fw-bold) var(--fs-body)/1.3 var(--font-ui)',
                color: on ? 'var(--brand)' : 'var(--text-muted)',
                transition: 'color .22s ease'
              }}>
                {label}
                {badge ? <span style={{
                  minWidth: 17, height: 17, padding: '0 5px', boxSizing: 'border-box', borderRadius: 9,
                  display: 'inline-flex', alignItems: 'center', justifyContent: 'center',
                  background: on ? 'var(--brand)' : 'var(--ivory-100)',
                  color: on ? 'var(--white)' : 'var(--text-muted)', font: 'var(--fw-bold) 10px/1 var(--font-num)'
                }}>{badge}</span> : null}
                <span style={{
                  position: 'absolute', left: 0, right: 0, bottom: 0, height: 2,
                  background: 'var(--brand)', transformOrigin: 'left center',
                  transform: on ? 'scaleX(1)' : 'scaleX(0)', opacity: on ? 1 : 0,
                  transition: 'transform .32s cubic-bezier(.2,.8,.2,1), opacity .24s ease'
                }} />
              </button>
            );
          })}
        </div>
      ) : null}
      {steps ? (
        <div style={{ padding: '32px 48px 0' }}>
          <StepBar onSelect={onStep} steps={D.steps.map((t, i) => ({
            title: t, caption: D.stepCaptions[i],
            state: i === step ? 'active' : i < step ? 'done' : 'todo'
          }))} />
        </div>
      ) : null}
      <main className="prototype-main" style={{
        flex: 1, padding: steps ? '24px 48px 0' : subnav ? '26px 48px 0' : '32px 48px 0', display: 'flex', gap: 'var(--gutter)',
        flexDirection: column ? 'column' : 'row', alignItems: 'stretch', minHeight: 0
      }}>
        {children}
      </main>
      <div style={{ height: 'var(--footer-h)', flex: '0 0 auto' }} />
    </div>
  );
};

prototypeWindow.TimelineStage = function TimelineStage({ locks = {}, footerNote, cards, rows = 3, header, actions, below }) {
  const { Panel, Timeline, TimelineSlot, GameCard, Button, IconButton } = DS;
  const D = prototypeWindow.LF_DATA;
  const list = cards || Object.values(D.cards);
  return (
    <Panel
      icon={<span style={{ fontSize: 15 }}>🗓</span>}
      title="1년 타임라인" subtitle="카드를 드래그하여 원하는 월에 배치하세요" pad={false}
      style={{ flex: 1, minWidth: 0 }}
      actions={<>
        {actions}
        <Button variant="secondary" size="sm" icon="📍">오늘로 이동</Button>
      </>}
    >
      {header ? <div style={{ padding: '0 var(--card-pad) 12px' }}>{header}</div> : null}
      <div style={{ padding: '0 var(--card-pad)' }}>
        <Timeline rows={rows} rowHeight={62} sceneryHeight={104}>
          {list.map(c => (
            <TimelineSlot key={c.id} month={c.month} row={c.row} rowHeight={62}>
              <GameCard category={c.category} label={c.timelineLabel} amount={c.amount}
                icon={prototypeWindow.pxIcon(c.icon)} locked={!!locks[c.id]} />
            </TimelineSlot>
          ))}
        </Timeline>
      </div>
      {below ? <div style={{ padding: '14px var(--card-pad) 0' }}>{below}</div> : null}
      <footer style={{
        display: 'flex', alignItems: 'center', gap: 16, padding: '11px var(--card-pad)',
        borderTop: '1px solid var(--line-soft)', marginTop: 12
      }}>
        <span style={{ font: 'var(--fw-regular) var(--fs-xs)/1.5 var(--font-ui)', color: 'var(--text-muted)', flex: 1 }}>{footerNote}</span>
        {[['decision', '의사결정'], ['shock', '갑작스런 변화'], ['sudden', '돌발 지출']].map(([k, l]) => (
          <span key={k} style={{ display: 'inline-flex', alignItems: 'center', gap: 6, font: 'var(--fw-bold) var(--fs-xs)/1 var(--font-ui)', color: 'var(--text-body)' }}>
            <span style={{ width: 9, height: 9, borderRadius: 3, background: `var(--${k}-dot)` }} />{l}
          </span>
        ))}
      </footer>
    </Panel>
  );
};

