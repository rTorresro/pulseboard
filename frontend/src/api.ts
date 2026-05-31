/* Pulseboard API adapter.
   Translates between the UI's expected shapes and the backend's
   contract (see /API_CONTRACT.md). The only file that talks to the network. */

import { LS_TOKEN, LS_USER } from './constants';
import type {
  AuthResponse, BackendAlert, BackendContextBreakdown,
  CompleteTaskPayload, CreateTaskPayload, DashboardSummary,
  StreakResponse, SummaryResponse, Task, UiAlert,
  UiContextBreakdown, UiWeekly, User, WeeklyEntry,
} from './types';

const API_BASE = import.meta.env.VITE_API_BASE ?? 'http://localhost:8081';

/* ---------- session storage ---------- */
const getToken = (): string | null => localStorage.getItem(LS_TOKEN);
const setToken = (t: string | null) =>
  t ? localStorage.setItem(LS_TOKEN, t) : localStorage.removeItem(LS_TOKEN);
const setStoredUser = (u: User | null) =>
  u ? localStorage.setItem(LS_USER, JSON.stringify(u)) : localStorage.removeItem(LS_USER);
const getStoredUser = (): User | null => {
  try { return JSON.parse(localStorage.getItem(LS_USER) || 'null'); }
  catch { return null; }
};

export class ApiError extends Error {
  status: number;
  constructor(message: string, status: number) { super(message); this.status = status; }
}

/* ---------- fetch wrapper ---------- */
async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' };
  const tok = getToken();
  if (tok) headers['Authorization'] = `Bearer ${tok}`;

  let res: Response;
  try {
    res = await fetch(API_BASE + path, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
    });
  } catch (e: unknown) {
    throw new ApiError(`Network error — is the backend running on ${API_BASE}?`, 0);
  }

  if (res.status === 401) {
    setToken(null); setStoredUser(null);
    throw new ApiError('Session expired — please sign in again', 401);
  }
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) {
    const msg = (data as { message?: string } | null)?.message ?? `Request failed (${res.status})`;
    throw new ApiError(msg, res.status);
  }
  return data as T;
}

/* ---------- helpers ---------- */
// Mirrors PulseScoreCalculator on the backend.
function computePulseScore(completionRate: number, avgEnergy: number, currentStreak: number): number {
  const completion = (completionRate || 0) * 50;
  const energy = ((avgEnergy || 0) / 5) * 30;
  const streak = Math.min((currentStreak || 0) * 2, 20);
  return Math.round(completion + energy + streak);
}

function ymd(date: Date): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${p(date.getMonth() + 1)}-${p(date.getDate())}`;
}

/* ---------- AUTH ---------- */
async function loginOrRegister(path: string, body: Record<string, string>): Promise<User> {
  const r = await request<AuthResponse>('POST', path, body);
  setToken(r.token);
  const user: User = { id: r.userId, email: r.email, name: r.name };
  setStoredUser(user);
  return user;
}

export const auth = {
  login: (email: string, password: string) =>
    loginOrRegister('/api/auth/login', { email, password }),
  register: (name: string, email: string, password: string) =>
    loginOrRegister('/api/auth/register', { name, email, password }),
  logout: () => { setToken(null); setStoredUser(null); },
  currentUser: (): User | null => getStoredUser(),
  isAuthed: (): boolean => !!getToken(),
};

/* ---------- TASKS (passthrough — backend shape matches UI Task) ---------- */
export const tasks = {
  list: () => request<Task[]>('GET', '/api/tasks'),
  create: (payload: CreateTaskPayload) => request<Task>('POST', '/api/tasks', payload),
  complete: (id: number, payload: CompleteTaskPayload) =>
    request<Task>('PATCH', `/api/tasks/${id}/complete`, payload),
  abandon: (id: number) => request<Task>('PATCH', `/api/tasks/${id}/abandon`),
  remove: (id: number) => request<null>('DELETE', `/api/tasks/${id}`),
};

/* ---------- ALERTS ---------- */
const ALERT_TITLES: Record<string, string> = {
  AT_RISK_TASK: 'Task at risk',
  PATTERN_WARNING: 'Pattern detected',
  STREAK_AT_RISK: 'Streak at risk',
};
const ALERT_SEVERITY: Record<string, UiAlert['severity']> = {
  INFO: 'INFO', WARNING: 'WARNING', CRITICAL: 'DANGER',
};

export const alerts = {
  list: async (): Promise<UiAlert[]> => {
    const raw = await request<BackendAlert[]>('GET', '/api/alerts');
    return raw.map((a, i) => ({
      id: a.relatedTaskId != null ? `task-${a.relatedTaskId}` : `${a.type}-${i}`,
      type: a.type,
      severity: ALERT_SEVERITY[a.severity] ?? 'INFO',
      title: ALERT_TITLES[a.type] ?? 'Notice',
      message: a.message,
      relatedTaskId: a.relatedTaskId,
    }));
  },
};

/* ---------- ANALYTICS ---------- */
export const analytics = {
  summary: async (): Promise<DashboardSummary> => {
    const today = new Date();
    const yesterday = new Date(today); yesterday.setDate(yesterday.getDate() - 1);
    const tStr = ymd(today), yStr = ymd(yesterday);

    const [sumToday, sumYesterday, streaks] = await Promise.all([
      request<SummaryResponse>('GET', `/api/analytics/summary?from=${tStr}&to=${tStr}`),
      request<SummaryResponse>('GET', `/api/analytics/summary?from=${yStr}&to=${yStr}`),
      request<StreakResponse>('GET', '/api/analytics/streaks'),
    ]);

    const todayPulse = computePulseScore(
      sumToday.completionRate, sumToday.averageEnergyRating ?? 0, streaks.currentStreak
    );
    const yesterdayPulse = computePulseScore(
      sumYesterday.completionRate, sumYesterday.averageEnergyRating ?? 0, streaks.currentStreak
    );

    return {
      pulseScore: todayPulse,
      pulseDelta: todayPulse - yesterdayPulse,
      streak: streaks.currentStreak,
      plannedToday: sumToday.totalPlanned,
      completedToday: sumToday.totalCompleted,
      completionRate: Math.round((sumToday.completionRate || 0) * 100),
      avgStartDelayMin: sumToday.planVsRealityGapMinutes != null
        ? Math.round(sumToday.planVsRealityGapMinutes)
        : null,
      hasAnyCompletedEver: streaks.lastCompletedDate != null,
    };
  },

  weekly: async (): Promise<UiWeekly> => {
    const entries = await request<WeeklyEntry[]>('GET', '/api/analytics/weekly');
    return {
      labels: entries.map(e => {
        const [, m, d] = e.weekStart.split('-').map(Number);
        return `${m}/${d}`;
      }),
      completion: entries.map(e => Math.round((e.completionRate || 0) * 100)),
      pulse: entries.map(e => Math.round(e.pulseScore || 0)),
    };
  },

  context: async (): Promise<UiContextBreakdown[]> => {
    const rows = await request<BackendContextBreakdown[]>('GET', '/api/analytics/by-context');
    return rows.map(r => ({
      contextType: r.contextType,
      completionRate: Math.round((r.completionRate || 0) * 100),
      count: r.total,
    }));
  },
};

export const api = { auth, tasks, alerts, analytics };
