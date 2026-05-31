import { useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { api } from '../api';
import { CONTEXT } from '../constants';
import type { ContextType, UiContextBreakdown, UiWeekly } from '../types';
import * as Icon from '../components/Icon';
import { BarChart, HBars, LineChart } from '../components/Charts';
import { ErrorState, Loading } from '../components/ui';

export function Analytics() {
  const [weekly, setWeekly] = useState<UiWeekly | null>(null);
  const [context, setContext] = useState<UiContextBreakdown[] | null>(null);
  const [loading, setLoading] = useState(true);
  const [err, setErr] = useState('');

  async function load() {
    setLoading(true); setErr('');
    try {
      const [w, c] = await Promise.all([api.analytics.weekly(), api.analytics.context()]);
      setWeekly(w); setContext(c);
    } catch (e) { setErr((e as Error).message); }
    setLoading(false);
  }
  useEffect(() => { load(); }, []);

  if (loading) return <div className="page"><Loading label="Crunching 8 weeks of data…" /></div>;
  if (err || !weekly || !context) return <div className="page"><ErrorState message={err || 'No data'} onRetry={load} /></div>;

  const avgComp = weekly.completion.length
    ? Math.round(weekly.completion.reduce((a, b) => a + b, 0) / weekly.completion.length) : 0;
  const avgPulse = weekly.pulse.length
    ? Math.round(weekly.pulse.reduce((a, b) => a + b, 0) / weekly.pulse.length) : 0;
  const compDelta = (weekly.completion.at(-1) ?? 0) - (weekly.completion.at(-2) ?? 0);
  const pulseDelta = (weekly.pulse.at(-1) ?? 0) - (weekly.pulse.at(-2) ?? 0);

  const hasAnyData = context.some(c => c.count > 0);
  const ranked = [...context].filter(c => c.count > 0).sort((a, b) => b.completionRate - a.completionRate);
  const best = ranked[0];
  const worst = ranked.at(-1);

  return (
    <div className="page">
      <div style={{ marginBottom: 22 }}>
        <h1 style={{ margin: 0, fontSize: 22, fontWeight: 650, letterSpacing: '-0.02em', color: 'var(--text-hi)' }}>Analytics</h1>
        <p className="muted" style={{ margin: '4px 0 0', fontSize: 13 }}>Your productivity patterns over the last 8 weeks.</p>
      </div>

      {hasAnyData && best && worst && best !== worst ? (
        <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 18, marginBottom: 16, background: 'linear-gradient(100deg, rgba(158,206,106,0.08), transparent 60%)', borderColor: 'rgba(158,206,106,0.2)' }}>
          <div style={{ width: 48, height: 48, borderRadius: 13, background: CONTEXT[best.contextType as ContextType].color + '22', color: CONTEXT[best.contextType as ContextType].color, display: 'grid', placeItems: 'center', flex: '0 0 48px' }}>
            <Icon.Sparkle size={24} />
          </div>
          <div style={{ flex: 1 }}>
            <div className="eyebrow" style={{ marginBottom: 3 }}>Your edge</div>
            <div style={{ fontSize: 16, color: 'var(--text-hi)', fontWeight: 600 }}>
              You perform best during{' '}
              <span style={{ color: CONTEXT[best.contextType as ContextType].color }}>
                {CONTEXT[best.contextType as ContextType].label}
              </span> blocks
            </div>
            <div className="muted" style={{ fontSize: 12.5, marginTop: 2 }}>
              {best.completionRate}% completion across {best.count} blocks · {worst.completionRate}% during {CONTEXT[worst.contextType as ContextType].label} — schedule hard work into your strong context.
            </div>
          </div>
        </div>
      ) : (
        <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 18, marginBottom: 16 }}>
          <div style={{ width: 48, height: 48, borderRadius: 13, background: 'var(--accent-dim)', color: 'var(--accent)', display: 'grid', placeItems: 'center', flex: '0 0 48px' }}>
            <Icon.Sparkle size={24} />
          </div>
          <div style={{ flex: 1 }}>
            <div className="eyebrow" style={{ marginBottom: 3 }}>Not enough data yet</div>
            <div style={{ fontSize: 15, color: 'var(--text-hi)', fontWeight: 550 }}>
              Complete tasks across a few context types to surface your strongest one
            </div>
            <div className="muted" style={{ fontSize: 12.5, marginTop: 2 }}>
              You'll see your best/worst context here once you have at least one completion in two or more categories.
            </div>
          </div>
        </div>
      )}

      <div className="grid" style={{ gridTemplateColumns: '1fr 1fr', gap: 16, marginBottom: 16 }}>
        <ChartCard title="Completion rate" icon={Icon.Trend} stat={avgComp + '%'} statLabel="8-wk avg" delta={compDelta}>
          <LineChart labels={weekly.labels} data={weekly.completion} color="#7aa2f7" unit="%" />
        </ChartCard>
        <ChartCard title="Pulse score" icon={Icon.Pulse} stat={avgPulse} statLabel="8-wk avg" delta={pulseDelta}>
          <BarChart labels={weekly.labels} data={weekly.pulse} color="#bb9af7" />
        </ChartCard>
      </div>

      <div className="card card-pad-lg">
        <div className="card-head">
          <span className="card-title vcenter" style={{ gap: 7 }}><Icon.Chart size={15} /> Completion rate by context</span>
          <span className="muted" style={{ fontSize: 12 }}>Last 8 weeks</span>
        </div>
        <HBars items={context} />
      </div>
    </div>
  );
}

interface ChartCardProps {
  title: string;
  icon: (p: { size?: number }) => JSX.Element;
  stat: string | number;
  statLabel: string;
  delta: number;
  children: ReactNode;
}

function ChartCard({ title, icon: Ic, stat, statLabel, delta, children }: ChartCardProps) {
  const up = delta >= 0;
  return (
    <div className="card card-pad-lg">
      <div className="between" style={{ marginBottom: 14, alignItems: 'flex-start' }}>
        <div>
          <span className="card-title vcenter" style={{ gap: 7 }}><Ic size={15} /> {title}</span>
          <div className="vcenter" style={{ gap: 9, marginTop: 8, alignItems: 'baseline' }}>
            <span className="stat-value" style={{ fontSize: 26 }}>{stat}</span>
            <span className={'delta ' + (up ? 'up' : 'down')}>{up ? '▴' : '▾'} {Math.abs(delta)} {statLabel ? 'wk/wk' : ''}</span>
          </div>
        </div>
        <span className="eyebrow">{statLabel}</span>
      </div>
      {children}
    </div>
  );
}
