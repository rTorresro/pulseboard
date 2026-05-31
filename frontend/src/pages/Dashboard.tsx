import { useEffect, useState } from 'react';
import { api } from '../api';
import { CONTEXT } from '../constants';
import type { ContextType, DashboardSummary, Task, TaskStatus, UiAlert, User } from '../types';
import * as Icon from '../components/Icon';
import { PulseRing } from '../components/Charts';
import { AlertRow, ContextBadge, ErrorState, Loading, StatCard, fmtTime } from '../components/ui';

function sameDay(a: string, b: Date): boolean {
  const x = new Date(a);
  return x.toDateString() === b.toDateString();
}
function greet(): string {
  const h = new Date().getHours();
  return h < 12 ? 'Good morning' : h < 18 ? 'Good afternoon' : 'Good evening';
}
function pulseLabel(v: number): string {
  return v >= 80 ? 'Excellent' : v >= 65 ? 'On track' : v >= 50 ? 'Steady' : 'Needs focus';
}

function StatusDot({ status }: { status: TaskStatus }) {
  if (status === 'COMPLETED') return <span style={{ color: 'var(--success)' }}><Icon.Check size={15} /></span>;
  if (status === 'ABANDONED') return <span style={{ color: 'var(--danger)' }}><Icon.X size={14} /></span>;
  return <span className="dot" style={{ background: 'var(--text-dim)', width: 8, height: 8 }}></span>;
}

interface Props {
  onOpenTask: (task: Task | null) => void;
  user: User | null;
}

export function Dashboard({ onOpenTask, user }: Props) {
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [alerts, setAlerts] = useState<UiAlert[]>([]);
  const [tasks, setTasks] = useState<Task[]>([]);
  const [err, setErr] = useState('');
  const [loading, setLoading] = useState(true);

  async function load() {
    setLoading(true); setErr('');
    try {
      const [s, a, t] = await Promise.all([
        api.analytics.summary(),
        api.alerts.list(),
        api.tasks.list(),
      ]);
      setSummary(s); setAlerts(a); setTasks(t);
    } catch (e) { setErr((e as Error).message); }
    setLoading(false);
  }
  useEffect(() => { load(); }, []);

  if (loading) return <div className="page"><Loading label="Loading your pulse…" /></div>;
  if (err || !summary) return <div className="page"><ErrorState message={err || 'No data'} onRetry={load} /></div>;

  const now = new Date();

  // Brand-new user — no tasks at all. Skip the misleading-zeros dashboard.
  if (tasks.length === 0) {
    return (
      <div className="page">
        <div className="between" style={{ marginBottom: 22, alignItems: 'flex-end' }}>
          <div>
            <div className="eyebrow" style={{ marginBottom: 4 }}>{now.toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric' })}</div>
            <h1 style={{ margin: 0, fontSize: 24, fontWeight: 650, letterSpacing: '-0.02em', color: 'var(--text-hi)' }}>
              {greet()}, {(user?.name ?? 'there').split(' ')[0]}
            </h1>
          </div>
        </div>
        <div className="card card-pad-lg" style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 16, padding: 48, textAlign: 'center' }}>
          <div style={{ width: 56, height: 56, borderRadius: 14, background: 'var(--accent-dim)', color: 'var(--accent)', display: 'grid', placeItems: 'center' }}>
            <Icon.Pulse size={28} />
          </div>
          <div>
            <div style={{ fontSize: 18, fontWeight: 650, color: 'var(--text-hi)', letterSpacing: '-0.015em' }}>Welcome to Pulseboard</div>
            <div className="muted" style={{ fontSize: 13, marginTop: 6, maxWidth: 380 }}>
              Pulseboard turns the work you plan into the work you measure. Schedule your first task to start tracking your pulse, streaks, and plan-vs-reality patterns.
            </div>
          </div>
          <button className="btn btn-primary" onClick={() => onOpenTask(null)} style={{ marginTop: 4 }}>
            <Icon.Plus size={16} /> Create your first task
          </button>
        </div>
      </div>
    );
  }

  const todayTasks = tasks
    .filter(t => t.scheduledStart && sameDay(t.scheduledStart, now))
    .sort((a, b) => new Date(a.scheduledStart!).getTime() - new Date(b.scheduledStart!).getTime());
  const upNext = todayTasks.find(t => t.status === 'PLANNED' && t.scheduledEnd && new Date(t.scheduledEnd) > now)
    ?? todayTasks.find(t => t.status === 'PLANNED');

  const pulseColor = summary.pulseScore >= 75 ? '#9ece6a' : summary.pulseScore >= 55 ? '#7aa2f7' : '#e0af68';

  return (
    <div className="page">
      <div className="between" style={{ marginBottom: 22, alignItems: 'flex-end' }}>
        <div>
          <div className="eyebrow" style={{ marginBottom: 4 }}>{now.toLocaleDateString(undefined, { weekday: 'long', month: 'long', day: 'numeric' })}</div>
          <h1 style={{ margin: 0, fontSize: 24, fontWeight: 650, letterSpacing: '-0.02em', color: 'var(--text-hi)' }}>
            {greet()}, {(user?.name ?? 'there').split(' ')[0]}
          </h1>
        </div>
        <button className="btn btn-primary" onClick={() => onOpenTask(null)}><Icon.Plus size={16} /> New task</button>
      </div>

      {alerts.length > 0 && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 9, marginBottom: 20 }}>
          {alerts.map(a => <AlertRow key={a.id} alert={a} />)}
        </div>
      )}

      <div className="grid" style={{ gridTemplateColumns: '300px 1fr', gap: 16, marginBottom: 16 }}>
        <div className="card card-pad-lg" style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', gap: 16 }}>
          <div className="between" style={{ width: '100%' }}>
            <span className="card-title vcenter" style={{ gap: 7 }}><Icon.Pulse size={15} /> Today's Pulse</span>
            <span className={'delta ' + (summary.pulseDelta >= 0 ? 'up' : 'down')}>
              {summary.pulseDelta >= 0 ? '▴' : '▾'} {Math.abs(summary.pulseDelta)} vs yest.
            </span>
          </div>
          <PulseRing value={summary.pulseScore} color={pulseColor} label="Pulse" sub={pulseLabel(summary.pulseScore)} />
          <div className="vcenter" style={{ gap: 8, background: 'var(--surface-2)', padding: '8px 14px', borderRadius: 10, border: '1px solid var(--border)' }}>
            <span style={{ color: 'var(--warning)' }}><Icon.Flame size={18} /></span>
            <span style={{ fontWeight: 700, color: 'var(--text-hi)', fontSize: 17 }} className="tnum">{summary.streak}</span>
            <span className="muted" style={{ fontSize: 12.5 }}>day streak</span>
          </div>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div className="grid" style={{ gridTemplateColumns: 'repeat(3, 1fr)', gap: 16 }}>
            <StatCard icon={Icon.Calendar} label="Planned today" value={summary.plannedToday} accent="var(--accent)" />
            <StatCard icon={Icon.CheckCircle} label="Completed" value={summary.completedToday} accent="var(--success)" />
            <StatCard
              icon={Icon.Target} label="Completion rate"
              value={summary.completionRate + '%'} accent="var(--cyan)"
              delta={{ dir: summary.completionRate >= 60 ? 'up' : 'down', text: 'today' }}
            />
          </div>

          <div className="card" style={{ display: 'flex', alignItems: 'center', gap: 18, flex: 1 }}>
            <div style={{ width: 46, height: 46, borderRadius: 12, background: 'var(--warning-dim)', color: 'var(--warning)', display: 'grid', placeItems: 'center', flex: '0 0 46px' }}>
              <Icon.Clock size={22} />
            </div>
            <div style={{ flex: 1 }}>
              <div className="eyebrow" style={{ marginBottom: 3 }}>Plan vs. reality</div>
              {summary.avgStartDelayMin !== null ? (
                <>
                  <div style={{ fontSize: 15, color: 'var(--text-hi)', fontWeight: 550 }}>
                    You start tasks an average of{' '}
                    <strong style={{ color: 'var(--warning)' }}>
                      {summary.avgStartDelayMin} min {summary.avgStartDelayMin >= 0 ? 'late' : 'early'}
                    </strong>
                  </div>
                  <div className="muted" style={{ fontSize: 12.5, marginTop: 2 }}>Across today's completed blocks. Lateness drags your Pulse — protect your first block.</div>
                </>
              ) : (
                <>
                  <div style={{ fontSize: 14, color: 'var(--text-hi)', fontWeight: 500 }}>
                    Not enough completed tasks today
                  </div>
                  <div className="muted" style={{ fontSize: 12.5, marginTop: 2 }}>Mark a planned task complete with a real start time to see how punctual you were.</div>
                </>
              )}
            </div>
          </div>
        </div>
      </div>

      <div className="card">
        <div className="card-head">
          <span className="card-title vcenter" style={{ gap: 7 }}><Icon.Calendar size={15} /> Today's schedule</span>
          <span className="muted" style={{ fontSize: 12 }}>{todayTasks.length} blocks</span>
        </div>
        {upNext && (
          <div className="vcenter" style={{ gap: 10, padding: '10px 12px', borderRadius: 10, background: 'var(--accent-dim)', border: '1px solid var(--border-accent)', marginBottom: 12 }}>
            <span style={{ color: 'var(--accent)' }}><Icon.Bolt size={16} /></span>
            <span style={{ fontSize: 12.5, color: 'var(--text)' }}>
              Up next · <strong style={{ color: 'var(--text-hi)' }}>{upNext.title}</strong>{' '}
              at {upNext.scheduledStart && fmtTime(upNext.scheduledStart)}
            </span>
          </div>
        )}
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          {todayTasks.length === 0 && (
            <div className="muted" style={{ padding: 20, textAlign: 'center', fontSize: 13 }}>No tasks scheduled today.</div>
          )}
          {todayTasks.map((t, i) => {
            const meta = CONTEXT[t.contextType as ContextType];
            return (
              <div key={t.id}>
                <div className="task-row" onClick={() => onOpenTask(t)}>
                  <span style={{ width: 3, height: 30, borderRadius: 3, background: meta.color, flex: '0 0 3px' }}></span>
                  <span className="mono" style={{ fontSize: 12, color: 'var(--text-muted)', width: 70, flex: '0 0 70px' }}>
                    {t.scheduledStart && fmtTime(t.scheduledStart)}
                  </span>
                  <span style={{ flex: 1, fontWeight: 550, color: t.status === 'ABANDONED' ? 'var(--text-muted)' : 'var(--text-hi)', minWidth: 0, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{t.title}</span>
                  <ContextBadge type={t.contextType} size="sm" />
                  <StatusDot status={t.status} />
                  <span className="dim"><Icon.ChevronRight size={15} /></span>
                </div>
                {i < todayTasks.length - 1 && <hr className="divider" />}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
