import { useState } from 'react';
import { CONTEXT } from '../constants';
import type { ContextType, UiContextBreakdown } from '../types';

/* ---------- Circular Pulse ring ---------- */
interface PulseRingProps {
  value?: number;
  size?: number;
  stroke?: number;
  color?: string;
  label?: string;
  sub?: string;
}
export function PulseRing({
  value = 0, size = 168, stroke = 13, color = '#7aa2f7', label = 'Pulse', sub,
}: PulseRingProps) {
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  const pct = Math.max(0, Math.min(100, value)) / 100;
  return (
    <div style={{ position: 'relative', width: size, height: size }}>
      <svg width={size} height={size} style={{ transform: 'rotate(-90deg)' }}>
        <circle cx={size / 2} cy={size / 2} r={r} fill="none" stroke="#18181d" strokeWidth={stroke} />
        <circle
          cx={size / 2} cy={size / 2} r={r} fill="none" stroke={color} strokeWidth={stroke}
          strokeLinecap="round" strokeDasharray={c}
          strokeDashoffset={c * (1 - pct)}
          style={{ transition: 'stroke-dashoffset 1.1s cubic-bezier(.2,.8,.2,1)' }}
        />
      </svg>
      <div style={{ position: 'absolute', inset: 0, display: 'grid', placeItems: 'center', textAlign: 'center' }}>
        <div>
          <div style={{ fontSize: size * 0.30, fontWeight: 700, color: 'var(--text-hi)', lineHeight: 1, letterSpacing: '-0.03em', fontVariantNumeric: 'tabular-nums' }}>{value}</div>
          <div style={{ fontSize: 11, color: 'var(--text-muted)', fontWeight: 600, textTransform: 'uppercase', letterSpacing: '0.08em', marginTop: 5 }}>{label}</div>
          {sub && <div style={{ fontSize: 11, color: 'var(--text-dim)', marginTop: 2 }}>{sub}</div>}
        </div>
      </div>
    </div>
  );
}

const W = 560, H = 220, PAD = { l: 34, r: 14, t: 16, b: 26 };
const innerW = W - PAD.l - PAD.r;
const innerH = H - PAD.t - PAD.b;

/* ---------- Line chart with area ---------- */
interface SeriesChartProps {
  labels?: string[];
  data?: number[];
  color?: string;
  unit?: string;
  max?: number;
}

export function LineChart({
  labels = [], data = [], color = '#7aa2f7', unit = '%', max = 100,
}: SeriesChartProps) {
  const [hover, setHover] = useState<number | null>(null);
  const n = data.length;
  const x = (i: number) => PAD.l + (n <= 1 ? innerW / 2 : (i / (n - 1)) * innerW);
  const y = (v: number) => PAD.t + innerH - (v / max) * innerH;
  const pts = data.map((v, i) => [x(i), y(v)] as const);
  const linePath = pts.map((p, i) => (i ? 'L' : 'M') + p[0] + ' ' + p[1]).join(' ');
  const areaPath = n > 0
    ? linePath + ` L ${x(n - 1)} ${PAD.t + innerH} L ${x(0)} ${PAD.t + innerH} Z`
    : '';
  const grid = [0, 25, 50, 75, 100];
  return (
    <svg viewBox={`0 0 ${W} ${H}`} width="100%" style={{ display: 'block' }} onMouseLeave={() => setHover(null)}>
      <defs>
        <linearGradient id="areaGrad" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor={color} stopOpacity="0.28" />
          <stop offset="100%" stopColor={color} stopOpacity="0" />
        </linearGradient>
      </defs>
      {grid.map(g => (
        <g key={g}>
          <line x1={PAD.l} x2={W - PAD.r} y1={y(g)} y2={y(g)} stroke="rgba(255,255,255,0.05)" />
          <text x={PAD.l - 8} y={y(g) + 3.5} textAnchor="end" fontSize="10" fill="#3b4261" fontFamily="var(--mono)">{g}</text>
        </g>
      ))}
      <path d={areaPath} fill="url(#areaGrad)" />
      <path d={linePath} fill="none" stroke={color} strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
      {pts.map(([cx, cy], i) => (
        <g key={i} onMouseEnter={() => setHover(i)} style={{ cursor: 'pointer' }}>
          <rect x={cx - innerW / (2 * Math.max(1, n - 1))} y={PAD.t} width={innerW / Math.max(1, n - 1)} height={innerH} fill="transparent" />
          <circle cx={cx} cy={cy} r={hover === i ? 5 : 3} fill="#0a0a0a" stroke={color} strokeWidth="2.2" />
          <text x={cx} y={H - 8} textAnchor="middle" fontSize="10" fill={hover === i ? '#c0caf5' : '#565f89'} fontFamily="var(--mono)">{labels[i]}</text>
          {hover === i && (
            <g>
              <rect x={cx - 22} y={cy - 30} width="44" height="20" rx="5" fill="#1a1a1f" stroke="rgba(255,255,255,0.1)" />
              <text x={cx} y={cy - 16} textAnchor="middle" fontSize="11" fontWeight="700" fill="#c0caf5" fontFamily="var(--mono)">{data[i]}{unit}</text>
            </g>
          )}
        </g>
      ))}
    </svg>
  );
}

/* ---------- Bar chart ---------- */
export function BarChart({
  labels = [], data = [], color = '#bb9af7', unit = '', max = 100,
}: SeriesChartProps) {
  const [hover, setHover] = useState<number | null>(null);
  const n = data.length;
  const slot = innerW / Math.max(1, n);
  const bw = Math.min(34, slot * 0.56);
  const y = (v: number) => PAD.t + innerH - (v / max) * innerH;
  const grid = [0, 25, 50, 75, 100];
  return (
    <svg viewBox={`0 0 ${W} ${H}`} width="100%" style={{ display: 'block' }} onMouseLeave={() => setHover(null)}>
      <defs>
        <linearGradient id="barGrad" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0%" stopColor={color} stopOpacity="0.95" />
          <stop offset="100%" stopColor={color} stopOpacity="0.45" />
        </linearGradient>
      </defs>
      {grid.map(g => (
        <g key={g}>
          <line x1={PAD.l} x2={W - PAD.r} y1={y(g)} y2={y(g)} stroke="rgba(255,255,255,0.05)" />
          <text x={PAD.l - 8} y={y(g) + 3.5} textAnchor="end" fontSize="10" fill="#3b4261" fontFamily="var(--mono)">{g}</text>
        </g>
      ))}
      {data.map((v, i) => {
        const cx = PAD.l + slot * i + slot / 2;
        const on = hover === i;
        return (
          <g key={i} onMouseEnter={() => setHover(i)} style={{ cursor: 'pointer' }}>
            <rect
              x={cx - bw / 2} y={y(v)} width={bw} height={PAD.t + innerH - y(v)} rx="4"
              fill="url(#barGrad)"
              style={{ filter: on ? 'brightness(1.2)' : 'none', transition: 'filter .1s' }}
            />
            <text x={cx} y={H - 8} textAnchor="middle" fontSize="10" fill={on ? '#c0caf5' : '#565f89'} fontFamily="var(--mono)">{labels[i]}</text>
            {on && <text x={cx} y={y(v) - 7} textAnchor="middle" fontSize="11" fontWeight="700" fill="#c0caf5" fontFamily="var(--mono)">{v}{unit}</text>}
          </g>
        );
      })}
    </svg>
  );
}

/* ---------- Horizontal bars (context breakdown) ---------- */
export function HBars({ items = [] }: { items?: UiContextBreakdown[] }) {
  const max = 100;
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 13 }}>
      {items.map((it) => {
        const meta = CONTEXT[it.contextType as ContextType] ?? { label: it.contextType, color: '#7aa2f7' };
        return (
          <div key={it.contextType}>
            <div className="between" style={{ marginBottom: 6 }}>
              <span className="legend-chip"><span className="dot" style={{ background: meta.color }}></span>{meta.label}</span>
              <span className="mono" style={{ fontSize: 12, color: 'var(--text-hi)', fontWeight: 600 }}>{it.completionRate}%</span>
            </div>
            <div style={{ height: 8, background: 'var(--surface-3)', borderRadius: 5, overflow: 'hidden' }}>
              <div style={{ height: '100%', width: `${(it.completionRate / max) * 100}%`, background: meta.color, borderRadius: 5, transition: 'width 1s cubic-bezier(.2,.8,.2,1)', opacity: 0.9 }}></div>
            </div>
          </div>
        );
      })}
    </div>
  );
}
