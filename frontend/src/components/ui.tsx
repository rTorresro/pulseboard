import { useEffect, useState } from 'react';
import type { CSSProperties, ReactNode } from 'react';
import { CONTEXT } from '../constants';
import type { ContextType, TaskStatus, UiAlert } from '../types';
import * as Icon from './Icon';

/* ---------- formatting helpers ---------- */
export const fmtTime = (iso: string): string => {
  const d = new Date(iso);
  let h = d.getHours();
  const m = d.getMinutes();
  const ap = h >= 12 ? 'PM' : 'AM';
  h = h % 12 || 12;
  return `${h}:${String(m).padStart(2, '0')} ${ap}`;
};
export const fmtRange = (a: string, b: string) => `${fmtTime(a)} – ${fmtTime(b)}`;
export const toLocalInput = (iso?: string | null): string => {
  const d = iso ? new Date(iso) : new Date();
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
};

/* ---------- Context badge ---------- */
export function ContextBadge({ type, size }: { type: ContextType; size?: 'sm' }) {
  const meta = CONTEXT[type] ?? { label: type as string, color: '#7aa2f7' };
  return (
    <span className="badge" style={{ background: meta.color + '22', color: meta.color, fontSize: size === 'sm' ? 10.5 : 11 }}>
      <span className="dot" style={{ background: meta.color }}></span>{meta.label}
    </span>
  );
}

/* ---------- Status pill ---------- */
export function StatusPill({ status }: { status: TaskStatus }) {
  const map: Record<TaskStatus, { c: string; bg: string; t: string }> = {
    PLANNED:   { c: 'var(--text-muted)', bg: 'rgba(86,95,137,0.16)', t: 'Planned' },
    COMPLETED: { c: 'var(--success)',     bg: 'var(--success-dim)',    t: 'Completed' },
    ABANDONED: { c: 'var(--danger)',      bg: 'var(--danger-dim)',     t: 'Abandoned' },
  };
  const s = map[status];
  return <span className="badge" style={{ background: s.bg, color: s.c }}>{s.t}</span>;
}

/* ---------- Star rating ---------- */
interface StarRatingProps {
  value: number;
  onChange?: (v: number) => void;
  readOnly?: boolean;
}
export function StarRating({ value, onChange, readOnly }: StarRatingProps) {
  const [hover, setHover] = useState(0);
  return (
    <div className="stars">
      {[1, 2, 3, 4, 5].map(n => {
        const on = (hover || value) >= n;
        return (
          <span
            key={n} className={'star' + (on ? ' on' : '')}
            onMouseEnter={() => !readOnly && setHover(n)}
            onMouseLeave={() => !readOnly && setHover(0)}
            onClick={() => !readOnly && onChange && onChange(n)}
            style={{ cursor: readOnly ? 'default' : 'pointer' }}
          >
            {on ? <Icon.Star size={22} /> : <Icon.StarO size={22} />}
          </span>
        );
      })}
    </div>
  );
}

/* ---------- Modal shell ---------- */
interface ModalProps {
  children: ReactNode;
  onClose: () => void;
  width?: number;
}
export function Modal({ children, onClose, width }: ModalProps) {
  useEffect(() => {
    const k = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
    window.addEventListener('keydown', k);
    return () => window.removeEventListener('keydown', k);
  }, [onClose]);
  return (
    <div className="overlay" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className="modal" style={width ? { maxWidth: width } : undefined} onMouseDown={e => e.stopPropagation()}>
        {children}
      </div>
    </div>
  );
}

/* ---------- Stat card ---------- */
interface StatCardProps {
  icon?: (p: { size?: number }) => JSX.Element;
  label: string;
  value: ReactNode;
  sub?: string;
  accent?: string;
  delta?: { dir?: 'up' | 'down'; text: string };
}
export function StatCard({ icon: Ic, label, value, sub, accent, delta }: StatCardProps) {
  return (
    <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div className="between">
        <span className="stat-label">{label}</span>
        {Ic && <span style={{ color: accent || 'var(--text-dim)' }}><Ic size={17} /></span>}
      </div>
      <div className="vcenter" style={{ gap: 9, alignItems: 'baseline' as CSSProperties['alignItems'] }}>
        <span className="stat-value">{value}</span>
        {delta && (
          <span className={'delta ' + (delta.dir || 'up')}>
            {delta.dir === 'down' ? '▾' : '▴'} {delta.text}
          </span>
        )}
      </div>
      {sub && <span className="muted" style={{ fontSize: 12 }}>{sub}</span>}
    </div>
  );
}

/* ---------- Loading / Error ---------- */
export function Loading({ label }: { label?: string }) {
  return (
    <div style={{ display: 'grid', placeItems: 'center', padding: 60, gap: 12 }}>
      <div className="spinner"></div>
      {label && <span className="muted" style={{ fontSize: 12.5 }}>{label}</span>}
    </div>
  );
}
export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return (
    <div className="card" style={{ display: 'grid', placeItems: 'center', padding: 36, gap: 12, textAlign: 'center' }}>
      <span style={{ color: 'var(--danger)' }}><Icon.Alert size={26} /></span>
      <div style={{ color: 'var(--text-hi)', fontWeight: 600 }}>Something went wrong</div>
      <div className="muted" style={{ fontSize: 12.5, maxWidth: 320 }}>{message}</div>
      {onRetry && <button className="btn btn-sm" onClick={onRetry}>Retry</button>}
    </div>
  );
}

/* ---------- Alert row ---------- */
export function AlertRow({ alert }: { alert: UiAlert }) {
  const map: Record<UiAlert['severity'], { c: string; bg: string; icon: (p: { size?: number }) => JSX.Element; border: string }> = {
    INFO:    { c: 'var(--accent)',  bg: 'var(--accent-dim)',  icon: Icon.Info,  border: 'rgba(122,162,247,0.25)' },
    WARNING: { c: 'var(--warning)', bg: 'var(--warning-dim)', icon: Icon.Alert, border: 'rgba(224,175,104,0.28)' },
    DANGER:  { c: 'var(--danger)',  bg: 'var(--danger-dim)',  icon: Icon.Alert, border: 'rgba(247,118,142,0.3)' },
  };
  const s = map[alert.severity];
  const Ic = s.icon;
  return (
    <div className="alert" style={{ borderColor: s.border, background: 'var(--surface-1)' }}>
      <span className="a-icon" style={{ background: s.bg, color: s.c }}><Ic size={16} /></span>
      <div style={{ flex: 1, minWidth: 0 }}>
        <div style={{ fontWeight: 600, color: 'var(--text-hi)', fontSize: 13 }}>{alert.title}</div>
        <div className="muted" style={{ fontSize: 12.5 }}>{alert.message}</div>
      </div>
      <span className="badge" style={{ background: s.bg, color: s.c, flex: '0 0 auto' }}>{alert.severity}</span>
    </div>
  );
}
