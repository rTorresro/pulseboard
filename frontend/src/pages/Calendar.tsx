import { useEffect, useState } from 'react';
import { api } from '../api';
import { CONTEXT } from '../constants';
import type { ContextType, Task } from '../types';
import * as Icon from '../components/Icon';
import { ErrorState, Loading, fmtTime } from '../components/ui';

const DAY_START = 8;
const DAY_END = 19;
const HOUR_H = 52;

interface Props {
  onOpenTask: (task: Task) => void;
  weekStart: Date;
  onWeekChange: (dir: -1 | 0 | 1 | 'today') => void;
  reloadKey: number;
}

export function Calendar({ onOpenTask, weekStart, onWeekChange, reloadKey }: Props) {
  const [tasks, setTasks] = useState<Task[]>([]);
  const [loading, setLoading] = useState(true);
  const [err, setErr] = useState('');

  async function load() {
    setLoading(true); setErr('');
    try { setTasks(await api.tasks.list()); }
    catch (e) { setErr((e as Error).message); }
    setLoading(false);
  }
  useEffect(() => { load(); }, [reloadKey]);

  const days: Date[] = Array.from({ length: 7 }, (_, i) => {
    const d = new Date(weekStart); d.setDate(d.getDate() + i); return d;
  });
  const now = new Date();
  const hours = Array.from({ length: DAY_END - DAY_START }, (_, i) => DAY_START + i);

  const tasksForDay = (day: Date) =>
    tasks.filter(t => t.scheduledStart && new Date(t.scheduledStart).toDateString() === day.toDateString());

  function blockStyle(t: Task) {
    const s = new Date(t.scheduledStart!), e = new Date(t.scheduledEnd!);
    const startMin = (s.getHours() - DAY_START) * 60 + s.getMinutes();
    const dur = Math.max(28, (e.getTime() - s.getTime()) / 60000);
    const meta = CONTEXT[t.contextType as ContextType] ?? { color: '#7aa2f7', label: '' };
    return {
      top: (startMin / 60) * HOUR_H,
      height: (dur / 60) * HOUR_H - 4,
      background: meta.color + (t.status === 'COMPLETED' ? '20' : '2b'),
      borderLeftColor: meta.color,
      color: meta.color,
    };
  }

  const weekLabel = `${days[0].toLocaleDateString(undefined, { month: 'short', day: 'numeric' })} – ${days[6].toLocaleDateString(undefined, { month: 'short', day: 'numeric' })}`;
  const isThisWeek = days.some(d => d.toDateString() === now.toDateString());
  const nowTop = (((now.getHours() - DAY_START) * 60 + now.getMinutes()) / 60) * HOUR_H;
  const showNow = isThisWeek && now.getHours() >= DAY_START && now.getHours() < DAY_END;

  return (
    <div className="page" style={{ maxWidth: 1320 }}>
      <div className="between" style={{ marginBottom: 20 }}>
        <div className="vcenter" style={{ gap: 14 }}>
          <h1 style={{ margin: 0, fontSize: 22, fontWeight: 650, letterSpacing: '-0.02em', color: 'var(--text-hi)' }}>Schedule</h1>
          <div className="vcenter" style={{ gap: 2, background: 'var(--surface-1)', border: '1px solid var(--border)', borderRadius: 9, padding: 2 }}>
            <button className="icon-btn" onClick={() => onWeekChange(-1)}><Icon.ChevronLeft size={16} /></button>
            <button className="btn btn-sm btn-ghost" onClick={() => onWeekChange(0)} style={{ minWidth: 130, justifyContent: 'center' }}>{weekLabel}</button>
            <button className="icon-btn" onClick={() => onWeekChange(1)}><Icon.ChevronRight size={16} /></button>
          </div>
          {!isThisWeek && <button className="btn btn-sm" onClick={() => onWeekChange('today')}>Today</button>}
        </div>
        <div className="vcenter" style={{ gap: 16 }}>
          <div className="vcenter" style={{ gap: 12, flexWrap: 'wrap' }}>
            {Object.entries(CONTEXT).map(([k, v]) => (
              <span key={k} className="legend-chip"><span className="dot" style={{ background: v.color }}></span>{v.label}</span>
            ))}
          </div>
        </div>
      </div>

      {loading ? <Loading label="Loading schedule…" /> : err ? <ErrorState message={err} onRetry={load} /> : (
        <div className="cal-wrap">
          <div className="cal-grid">
            <div className="cal-corner"></div>
            {days.map((d, i) => {
              const today = d.toDateString() === now.toDateString();
              return (
                <div key={i} className={'cal-dayhead' + (today ? ' today' : '')}>
                  <div className="dh-name">{d.toLocaleDateString(undefined, { weekday: 'short' })}</div>
                  <div className="dh-num">{d.getDate()}</div>
                </div>
              );
            })}
          </div>
          <div className="cal-body">
            <div className="cal-hourcol">
              {hours.map(h => (
                <div key={h} className="cal-hour" style={{ height: HOUR_H }}>
                  <span className="cal-hour-label">{(h % 12) || 12}{h < 12 ? 'a' : 'p'}</span>
                </div>
              ))}
            </div>
            {days.map((day, di) => {
              const today = day.toDateString() === now.toDateString();
              return (
                <div key={di} className={'cal-col' + (today ? ' today' : '')}>
                  {hours.map(h => <div key={h} className="cal-hline" style={{ height: HOUR_H }}></div>)}
                  {showNow && today && <div className="cal-nowline" style={{ top: nowTop }}></div>}
                  {tasksForDay(day).map(t => {
                    const st = blockStyle(t);
                    return (
                      <div
                        key={t.id}
                        className={'block ' + (t.status === 'COMPLETED' ? 'done' : t.status === 'ABANDONED' ? 'abandoned' : '')}
                        style={st}
                        onClick={() => onOpenTask(t)}
                      >
                        <div className="block-title">{t.status === 'COMPLETED' && '✓ '}{t.title}</div>
                        <div className="block-time" style={{ color: st.color }}>{t.scheduledStart && fmtTime(t.scheduledStart)}</div>
                      </div>
                    );
                  })}
                </div>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
