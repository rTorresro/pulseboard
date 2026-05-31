import { useState } from 'react';
import type { FormEvent } from 'react';
import { api } from '../api';
import type { User } from '../types';
import * as Icon from '../components/Icon';

export function Auth({ onAuthed }: { onAuthed: (u: User) => void }) {
  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('test@pulseboard.dev');
  const [password, setPassword] = useState('password123');
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');

  async function submit(e: FormEvent) {
    e.preventDefault();
    setBusy(true); setErr('');
    try {
      const user = mode === 'login'
        ? await api.auth.login(email, password)
        : await api.auth.register(name, email, password);
      onAuthed(user);
    } catch (e) { setErr((e as Error).message); setBusy(false); }
  }

  return (
    <div style={{ minHeight: '100%', display: 'grid', gridTemplateColumns: '1fr', placeItems: 'center', padding: 24, position: 'relative', overflow: 'hidden' }}>
      <div style={{ position: 'absolute', inset: 0, background: 'radial-gradient(720px 460px at 50% -10%, rgba(122,162,247,0.10), transparent 70%), radial-gradient(420px 320px at 50% 110%, rgba(122,162,247,0.04), transparent 70%)', pointerEvents: 'none' }}></div>

      <div style={{ width: '100%', maxWidth: 380, position: 'relative' }}>
        <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 14, marginBottom: 26 }}>
          <div className="brand-mark" style={{ width: 44, height: 44, borderRadius: 12 }}>
            <span style={{ color: '#0a0e1a' }}><Icon.Pulse size={24} sw={2.2} /></span>
          </div>
          <div style={{ textAlign: 'center' }}>
            <div style={{ fontSize: 21, fontWeight: 700, color: 'var(--text-hi)', letterSpacing: '-0.02em' }}>Pulseboard</div>
            <div className="muted" style={{ fontSize: 13 }}>Productivity intelligence</div>
          </div>
        </div>

        <div className="card card-pad-lg" style={{ boxShadow: 'var(--shadow)' }}>
          <div style={{ display: 'flex', gap: 2, background: 'var(--surface-2)', padding: 3, borderRadius: 10, marginBottom: 20 }}>
            {(['login', 'register'] as const).map(m => (
              <button
                key={m} type="button" onClick={() => { setMode(m); setErr(''); }}
                className="btn btn-sm"
                style={{
                  flex: 1, border: 'none',
                  background: mode === m ? 'var(--surface-3)' : 'transparent',
                  color: mode === m ? 'var(--text-hi)' : 'var(--text-muted)',
                  boxShadow: mode === m ? '0 1px 2px rgba(0,0,0,0.3)' : 'none',
                }}
              >
                {m === 'login' ? 'Sign in' : 'Create account'}
              </button>
            ))}
          </div>

          <form onSubmit={submit} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            {mode === 'register' && (
              <div className="field">
                <label className="label">Name</label>
                <input className="input" placeholder="Alex Rivera" value={name} onChange={e => setName(e.target.value)} required />
              </div>
            )}
            <div className="field">
              <label className="label">Email</label>
              <input className="input" type="email" placeholder="you@work.com" value={email} onChange={e => setEmail(e.target.value)} required />
            </div>
            <div className="field">
              <label className="label">Password</label>
              <input className="input" type="password" placeholder="••••••••" value={password} onChange={e => setPassword(e.target.value)} required />
            </div>

            {err && <div style={{ color: 'var(--danger)', fontSize: 12.5, display: 'flex', gap: 6, alignItems: 'center' }}><Icon.Alert size={14} /> {err}</div>}

            <button className="btn btn-primary" type="submit" disabled={busy} style={{ marginTop: 4, padding: '10px', fontSize: 13.5 }}>
              {busy ? <span className="spinner" style={{ width: 15, height: 15, borderTopColor: '#0a0e1a', borderColor: 'rgba(10,14,26,0.3)' }}></span> : <Icon.Arrow size={16} />}
              {busy ? 'Signing in…' : mode === 'login' ? 'Sign in to Pulseboard' : 'Create account'}
            </button>
          </form>
        </div>

        <div className="muted" style={{ textAlign: 'center', fontSize: 12, marginTop: 16 }}>
          {mode === 'login'
            ? <>Seeded test account: <strong style={{ color: 'var(--text)' }}>test@pulseboard.dev / password123</strong></>
            : 'JWT is stored locally and injected on every request.'}
        </div>
      </div>
    </div>
  );
}
