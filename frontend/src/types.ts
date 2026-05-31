/* TypeScript shapes matching API_CONTRACT.md exactly, plus
   UI-facing reshapes that the adapter in api.ts produces. */

export type ContextType = 'DEEP_FOCUS' | 'ADMIN' | 'CREATIVE' | 'MEETING' | 'OTHER';
export type TaskStatus = 'PLANNED' | 'COMPLETED' | 'ABANDONED';
export type AlertTypeName = 'AT_RISK_TASK' | 'PATTERN_WARNING' | 'STREAK_AT_RISK';
export type BackendAlertSeverity = 'INFO' | 'WARNING' | 'CRITICAL';
export type UiAlertSeverity = 'INFO' | 'WARNING' | 'DANGER';

/* ---- auth ---- */
export interface User {
  id: number;
  email: string;
  name: string;
}
export interface AuthResponse {
  token: string;
  tokenType: 'Bearer';
  expiresInMs: number;
  userId: number;
  email: string;
  name: string;
}

/* ---- task ---- */
export interface Task {
  id: number;
  userId: number;
  title: string;
  description: string | null;
  contextType: ContextType;
  status: TaskStatus;
  scheduledStart: string | null;
  scheduledEnd: string | null;
  actualStart: string | null;
  actualEnd: string | null;
  energyRating: number | null;
  createdAt: string;
}
export interface CreateTaskPayload {
  title: string;
  description?: string;
  contextType: ContextType;
  scheduledStart?: string;
  scheduledEnd?: string;
}
export interface CompleteTaskPayload {
  actualStart?: string;
  actualEnd?: string;
  energyRating?: number;
}

/* ---- alerts ---- */
export interface BackendAlert {
  type: AlertTypeName;
  message: string;
  severity: BackendAlertSeverity;
  relatedTaskId: number | null;
}
export interface UiAlert {
  id: string;
  type: AlertTypeName;
  severity: UiAlertSeverity;
  title: string;
  message: string;
  relatedTaskId: number | null;
}

/* ---- analytics (backend) ---- */
export interface SummaryResponse {
  from: string;
  to: string;
  totalPlanned: number;
  totalCompleted: number;
  totalAbandoned: number;
  completionRate: number; // 0..1
  averageEnergyRating: number | null;
  planVsRealityGapMinutes: number | null;
}
export interface StreakResponse {
  currentStreak: number;
  longestStreak: number;
  lastCompletedDate: string | null;
}
export interface WeeklyEntry {
  weekStart: string;
  plannedCount: number;
  completedCount: number;
  abandonedCount: number;
  completionRate: number; // 0..1
  pulseScore: number;
}
export interface BackendContextBreakdown {
  contextType: ContextType;
  total: number;
  completed: number;
  completionRate: number; // 0..1
  averageEnergyRating: number | null;
}

/* ---- analytics (UI-shaped, produced by adapter) ---- */
export interface DashboardSummary {
  pulseScore: number;
  pulseDelta: number;
  streak: number;
  plannedToday: number;
  completedToday: number;
  completionRate: number; // 0..100
  /** Null when no completed tasks with both scheduledStart and actualStart exist today. */
  avgStartDelayMin: number | null;
  /** True iff this user has ever completed a task (used to suppress misleading averages). */
  hasAnyCompletedEver: boolean;
}
export interface UiWeekly {
  labels: string[];
  completion: number[]; // 0..100
  pulse: number[]; // 0..100
}
export interface UiContextBreakdown {
  contextType: ContextType;
  completionRate: number; // 0..100
  count: number;
}
