import { useState } from 'react';
import type { ReactNode } from 'react';
import { api } from '../api';
import { CONTEXT } from '../constants';
import type { ContextType, Task } from '../types';
import * as Icon from './Icon';
import {
  ContextBadge, Modal, StarRating, StatusPill,
  fmtRange, toLocalInput,
} from './ui';

interface TaskModalProps {
  task: Task | null;
  defaultStart?: string;
  onClose: () => void;
  onSaved: () => void;
}

type Mode = 'edit' | 'detail' | 'complete';

export function TaskModal({ task, defaultStart, onClose, onSaved }: TaskModalProps) {
  const isNew = !task;
  const [mode, setMode] = useState<Mode>(isNew ? 'edit' : 'detail');
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');

  const [form, setForm] = useState(() => ({
    title: task?.title ?? '',
    description: task?.description ?? '',
    contextType: (task?.contextType ?? 'DEEP_FOCUS') as ContextType,
    scheduledStart: toLocalInput(task?.scheduledStart ?? defaultStart),
    scheduledEnd: toLocalInput(task?.scheduledEnd ?? (() => {
      const d = new Date(defaultStart ?? Date.now());
      d.setHours(d.getHours() + 1);
      return d.toISOString();
    })()),
  }));
  const set = <K extends keyof typeof form>(k: K, v: (typeof form)[K]) =>
    setForm(f => ({ ...f, [k]: v }));

  const [comp, setComp] = useState(() => ({
    actualStart: toLocalInput(task?.scheduledStart),
    actualEnd: toLocalInput(task?.scheduledEnd),
    energyRating: 4,
  }));
  const setC = <K extends keyof typeof comp>(k: K, v: (typeof comp)[K]) =>
    setComp(c => ({ ...c, [k]: v }));

  async function create() {
    if (!form.title.trim()) { setErr('Title is required'); return; }
    if (new Date(form.scheduledEnd) <= new Date(form.scheduledStart)) { setErr('End must be after start'); return; }
    setBusy(true); setErr('');
    try {
      await api.tasks.create({
        title: form.title.trim(),
        description: form.description.trim() || undefined,
        contextType: form.contextType,
        scheduledStart: new Date(form.scheduledStart).toISOString(),
        scheduledEnd: new Date(form.scheduledEnd).toISOString(),
      });
      onSaved();
    } catch (e) { setErr((e as Error).message); setBusy(false); }
  }

  async function doComplete() {
    if (!task) return;
    setBusy(true); setErr('');
    try {
      await api.tasks.complete(task.id, {
        actualStart: new Date(comp.actualStart).toISOString(),
        actualEnd: new Date(comp.actualEnd).toISOString(),
        energyRating: comp.energyRating,
      });
      onSaved();
    } catch (e) { setErr((e as Error).message); setBusy(false); }
  }

  async function doAbandon() {
    if (!task) return;
    setBusy(true); setErr('');
    try { await api.tasks.abandon(task.id); onSaved(); }
    catch (e) { setErr((e as Error).message); setBusy(false); }
  }

  const meta = CONTEXT[form.contextType]
    ?? (task ? CONTEXT[task.contextType] : undefined)
    ?? { color: '#7aa2f7', label: '' };

  const Header = ({ title }: { title: string }) => (
    <div className="modal-head">
      <div style={{ display: 'flex', gap: 12, alignItems: 'center' }}>
        <span style={{ width: 8, height: 36, borderRadius: 4, background: meta.color, display: 'block' }}></span>
        <div>
          <div style={{ fontSize: 16, fontWeight: 650, color: 'var(--text-hi)', letterSpacing: '-0.01em' }}>{title}</div>
          {!isNew && mode !== 'edit' && task && (
            <div className="muted" style={{ fontSize: 12.5, marginTop: 1 }}>
              {CONTEXT[task.contextType]?.label} · {new Date(task.scheduledStart ?? task.createdAt).toLocaleDateString(undefined, { weekday: 'long', month: 'short', day: 'numeric' })}
            </div>
          )}
        </div>
      </div>
      <button className="icon-btn" onClick={onClose}><Icon.X size={18} /></button>
    </div>
  );

  /* ============ DETAIL ============ */
  if (mode === 'detail' && task) {
    const lateMin = task.actualStart && task.scheduledStart
      ? Math.round((new Date(task.actualStart).getTime() - new Date(task.scheduledStart).getTime()) / 60000)
      : null;
    return (
      <Modal onClose={onClose}>
        <Header title={task.title} />
        <div className="modal-body" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <div style={{ display: 'flex', gap: 8 }}>
            <ContextBadge type={task.contextType} />
            <StatusPill status={task.status} />
          </div>
          {task.description && <p style={{ margin: 0, color: 'var(--text)', fontSize: 13.5, lineHeight: 1.6 }}>{task.description}</p>}
          <div className="grid" style={{ gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            {task.scheduledStart && task.scheduledEnd && (
              <Info label="Scheduled" value={fmtRange(task.scheduledStart, task.scheduledEnd)} icon={Icon.Calendar} />
            )}
            {task.status === 'COMPLETED' && task.actualStart && task.actualEnd && (
              <Info label="Actual" value={fmtRange(task.actualStart, task.actualEnd)} icon={Icon.Clock} />
            )}
            {lateMin != null && (
              <Info label="Start delay" value={lateMin <= 0 ? 'On time' : `${lateMin} min late`} icon={Icon.Target} accent={lateMin > 10 ? 'var(--warning)' : 'var(--success)'} />
            )}
            {task.energyRating && (
              <div className="field"><span className="eyebrow">Energy</span><StarRating value={task.energyRating} readOnly /></div>
            )}
          </div>
          {err && <div style={{ color: 'var(--danger)', fontSize: 12.5 }}>{err}</div>}
        </div>
        {task.status === 'PLANNED' && (
          <div className="modal-foot">
            <button className="btn btn-danger" disabled={busy} onClick={doAbandon}><Icon.X size={15} /> Abandon</button>
            <button className="btn btn-success" disabled={busy} onClick={() => setMode('complete')}><Icon.Check size={15} /> Complete</button>
          </div>
        )}
      </Modal>
    );
  }

  /* ============ COMPLETE ============ */
  if (mode === 'complete' && task) {
    const energyLabels = ['—', 'Drained', 'Low', 'Steady', 'Good', 'Peak'];
    return (
      <Modal onClose={onClose}>
        <Header title="Log completion" />
        <div className="modal-body" style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          <p className="muted" style={{ margin: 0, fontSize: 13 }}>
            When did you actually work on <strong style={{ color: 'var(--text-hi)' }}>{task.title}</strong>?
          </p>
          <div className="grid" style={{ gridTemplateColumns: '1fr 1fr', gap: 12 }}>
            <Field label="Actual start"><input type="datetime-local" className="input" value={comp.actualStart} onChange={e => setC('actualStart', e.target.value)} /></Field>
            <Field label="Actual end"><input type="datetime-local" className="input" value={comp.actualEnd} onChange={e => setC('actualEnd', e.target.value)} /></Field>
          </div>
          <div className="field">
            <span className="label">How was your energy?</span>
            <div className="vcenter" style={{ gap: 12 }}>
              <StarRating value={comp.energyRating} onChange={v => setC('energyRating', v)} />
              <span className="muted mono" style={{ fontSize: 12 }}>{energyLabels[comp.energyRating]}</span>
            </div>
          </div>
          {err && <div style={{ color: 'var(--danger)', fontSize: 12.5 }}>{err}</div>}
        </div>
        <div className="modal-foot">
          <button className="btn btn-ghost" disabled={busy} onClick={() => setMode('detail')}>Back</button>
          <button className="btn btn-success" disabled={busy} onClick={doComplete}>{busy ? 'Saving…' : 'Mark complete'}</button>
        </div>
      </Modal>
    );
  }

  /* ============ CREATE / EDIT ============ */
  return (
    <Modal onClose={onClose}>
      <Header title={isNew ? 'New task' : 'Edit task'} />
      <div className="modal-body" style={{ display: 'flex', flexDirection: 'column', gap: 15 }}>
        <Field label="Title">
          <input className="input" autoFocus placeholder="e.g. Ship onboarding API" value={form.title} onChange={e => set('title', e.target.value)} />
        </Field>
        <Field label="Description" optional>
          <textarea className="input" placeholder="What does done look like?" value={form.description} onChange={e => set('description', e.target.value)} />
        </Field>
        <Field label="Context type">
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
            {(Object.entries(CONTEXT) as Array<[ContextType, { label: string; color: string }]>).map(([k, v]) => (
              <button
                key={k} type="button" onClick={() => set('contextType', k)}
                className="btn"
                style={{
                  justifyContent: 'flex-start', gap: 7, padding: '8px 10px',
                  borderColor: form.contextType === k ? v.color : 'var(--border-strong)',
                  background: form.contextType === k ? v.color + '1e' : 'var(--surface-2)',
                  color: form.contextType === k ? v.color : 'var(--text-muted)',
                }}
              >
                <span className="dot" style={{ background: v.color }}></span>
                <span style={{ fontSize: 12 }}>{v.label}</span>
              </button>
            ))}
          </div>
        </Field>
        <div className="grid" style={{ gridTemplateColumns: '1fr 1fr', gap: 12 }}>
          <Field label="Scheduled start"><input type="datetime-local" className="input" value={form.scheduledStart} onChange={e => set('scheduledStart', e.target.value)} /></Field>
          <Field label="Scheduled end"><input type="datetime-local" className="input" value={form.scheduledEnd} onChange={e => set('scheduledEnd', e.target.value)} /></Field>
        </div>
        {err && <div style={{ color: 'var(--danger)', fontSize: 12.5 }}>{err}</div>}
      </div>
      <div className="modal-foot">
        <button className="btn btn-ghost" disabled={busy} onClick={onClose}>Cancel</button>
        <button className="btn btn-primary" disabled={busy} onClick={create}><Icon.Plus size={15} /> {busy ? 'Creating…' : 'Create task'}</button>
      </div>
    </Modal>
  );
}

function Field({ label, optional, children }: { label: string; optional?: boolean; children: ReactNode }) {
  return (
    <div className="field">
      <span className="label">{label}{optional && <span className="dim" style={{ fontWeight: 400 }}> · optional</span>}</span>
      {children}
    </div>
  );
}

function Info({ label, value, icon: Ic, accent }: { label: string; value: ReactNode; icon?: (p: { size?: number }) => JSX.Element; accent?: string }) {
  return (
    <div className="field" style={{ gap: 4 }}>
      <span className="eyebrow vcenter" style={{ gap: 5 }}>{Ic && <Ic size={13} />}{label}</span>
      <span style={{ fontSize: 13.5, fontWeight: 550, color: accent || 'var(--text-hi)' }} className="tnum">{value}</span>
    </div>
  );
}
