/**
 * 상태 뱃지.
 *
 * NFR-023 / FR-TWIN-011:
 * 색상만으로 안전·위험을 구분하지 않는다.
 * 반드시 색 + 아이콘 + 텍스트 3종을 함께 렌더한다.
 */

export type BadgeTone = 'ok' | 'warning' | 'critical' | 'info' | 'neutral'

const TONE: Record<BadgeTone, { icon: string; className: string; srPrefix: string }> = {
  ok: { icon: '●', className: 'bg-emerald-50 text-emerald-800 border-emerald-300', srPrefix: '정상' },
  warning: { icon: '▲', className: 'bg-amber-50 text-amber-900 border-amber-300', srPrefix: '주의' },
  critical: { icon: '■', className: 'bg-red-50 text-red-800 border-red-300', srPrefix: '위험' },
  info: { icon: '◆', className: 'bg-sky-50 text-sky-800 border-sky-300', srPrefix: '안내' },
  neutral: { icon: '○', className: 'bg-slate-50 text-slate-700 border-slate-300', srPrefix: '' },
}

export interface StatusBadgeProps {
  tone: BadgeTone
  /** 화면에 보이는 텍스트. 생략할 수 없다 — 색상만으로 구분하면 안 되기 때문이다. */
  label: string
}

export function StatusBadge({ tone, label }: StatusBadgeProps) {
  const t = TONE[tone]
  return (
    <span
      data-testid="status-badge"
      data-tone={tone}
      className={`inline-flex items-center gap-1.5 rounded border px-2 py-0.5 text-xs font-medium ${t.className}`}
    >
      <span aria-hidden="true">{t.icon}</span>
      <span>{label}</span>
      {t.srPrefix && <span className="sr-only">{t.srPrefix}</span>}
    </span>
  )
}
