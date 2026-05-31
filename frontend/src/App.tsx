import { useCallback, useEffect, useState } from 'react';
import { api } from './api';
import { startOfWeek } from './constants';
import type { Task, User } from './types';
import * as Icon from './components/Icon';
import { TaskModal } from './components/TaskModal';
import { Auth } from './pages/Auth';
import { Analytics } from './pages/Analytics';
import { Calendar } from './pages/Calendar';
import { Dashboard } from './pages/Dashboard';

type Route = 'dashboard' | 'calendar' | 'analytics';

const ROUTES: Array<{ key: Route; label: string; icon: (p: { size?: number }) => JSX.Element }> = [
  { key: 'dashboard', label: 'Dashboard', icon: Icon.Grid },
  { key: 'calendar',  label: 'Schedule',  icon: Icon.Calendar },
  { key: 'analytics', label: 'Analytics', icon: Icon.Chart },
];

const TITLES: Record<Route, { t: string; s: string }> = {
  dashboard: { t: 'Dashboard', s: 'Your pulse at a glance' },
  calendar:  { t: 'Schedule',  s: 'Plan your week in blocks' },
  analytics: { t: 'Analytics', s: 'Patterns over time' },
};

function getRouteFromHash(): Route {
  const r = location.hash.replace('#/', '');
  return r === 'calendar' || r === 'analytics' ? r : 'dashboard';
}

interface SidebarProps {
  route: Route;
  go: (r: Route) => void;
  user: User;
  onLogout: () => void;
}

function Sidebar({ route, go, user, onLogout }: SidebarProps) {
  return (
    <aside className="sidebar">
      <div className="brand">
        <div className="brand-mark"><span style={{ color: '#0a0e1a' }}><Icon.Pulse size={18} sw={2.2} /></span></div>
        <div>
          <div className="brand-name">Pulseboard</div>
          <div className="brand-sub">Productivity intel</div>
        </div>
      </div>

      <div className="nav-label">Workspace</div>
      {ROUTES.map(r => (
        <div
          key={r.key}
          className={'nav-item' + (route === r.key ? ' active' : '')}
          onClick={() => go(r.key)}
          title={r.label}
        >
          <r.icon size={17} />
          <span className="nav-item-label">{r.label}</span>
        </div>
      ))}

      <div className="nav-spacer"></div>

      <hr className="divider" style={{ margin: '8px 0' }} />
      <div className="user-chip" onClick={onLogout} title="Sign out">
        <div className="avatar">{(user.name || 'U').slice(0, 1).toUpperCase()}</div>
        <div style={{ flex: 1, minWidth: 0 }}>
          <div style={{ fontSize: 12.5, fontWeight: 600, color: 'var(--text-hi)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{user.name}</div>
          <div className="muted" style={{ fontSize: 11, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{user.email}</div>
        </div>
        <span className="dim"><Icon.Logout size={16} /></span>
      </div>
    </aside>
  );
}

function defaultSlot(): string {
  const d = new Date();
  d.setMinutes(0, 0, 0);
  d.setHours(Math.min(Math.max(d.getHours() + 1, 9), 17));
  return d.toISOString();
}

export default function App() {
  const [user, setUser] = useState<User | null>(() => api.auth.isAuthed() ? api.auth.currentUser() : null);
  const [route, setRoute] = useState<Route>(getRouteFromHash);
  const [modal, setModal] = useState<{ task: Task | null } | null>(null);
  const [reloadKey, setReloadKey] = useState(0);
  const [weekStart, setWeekStart] = useState<Date>(() => startOfWeek(new Date()));

  useEffect(() => {
    const onHash = () => setRoute(getRouteFromHash());
    window.addEventListener('hashchange', onHash);
    return () => window.removeEventListener('hashchange', onHash);
  }, []);

  const go = useCallback((r: Route) => { location.hash = '#/' + r; setRoute(r); }, []);
  const onAuthed = (u: User) => { setUser(u); go('dashboard'); };
  const onLogout = () => { api.auth.logout(); setUser(null); };

  const openTask = useCallback((task: Task | null) => setModal({ task }), []);
  const onSaved = () => { setModal(null); setReloadKey(k => k + 1); };

  function changeWeek(dir: -1 | 0 | 1 | 'today') {
    if (dir === 'today' || dir === 0) { setWeekStart(startOfWeek(new Date())); return; }
    setWeekStart(w => { const d = new Date(w); d.setDate(d.getDate() + dir * 7); return d; });
  }

  if (!user) return <div style={{ height: '100%' }}><Auth onAuthed={onAuthed} /></div>;

  const meta = TITLES[route];

  return (
    <div className="app">
      <Sidebar route={route} go={go} user={user} onLogout={onLogout} />
      <main className="main">
        <div className="topbar">
          <div className="vcenter">
            <span className="topbar-title">{meta.t}</span>
            <span className="topbar-sub">{meta.s}</span>
          </div>
          <div className="vcenter" style={{ gap: 10 }}>
            <button className="btn btn-sm" onClick={() => openTask(null)}><Icon.Plus size={15} /> New</button>
          </div>
        </div>
        <div className="scroll-area" key={route + reloadKey}>
          {route === 'dashboard' && <Dashboard onOpenTask={openTask} user={user} />}
          {route === 'calendar' && <Calendar onOpenTask={openTask} weekStart={weekStart} onWeekChange={changeWeek} reloadKey={reloadKey} />}
          {route === 'analytics' && <Analytics />}
        </div>
      </main>

      {modal && (
        <TaskModal
          task={modal.task}
          defaultStart={defaultSlot()}
          onClose={() => setModal(null)}
          onSaved={onSaved}
        />
      )}
    </div>
  );
}
