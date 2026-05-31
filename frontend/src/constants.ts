import type { ContextType } from './types';

export const LS_USER = 'pb_user_v2';
export const LS_TOKEN = 'pb_token';

export const CONTEXT: Record<ContextType, { label: string; color: string }> = {
  DEEP_FOCUS: { label: 'Deep Focus', color: '#7aa2f7' },
  MEETING:    { label: 'Meeting',    color: '#bb9af7' },
  CREATIVE:   { label: 'Creative',   color: '#f7768e' },
  ADMIN:      { label: 'Admin',      color: '#e0af68' },
  OTHER:      { label: 'Other',      color: '#9ece6a' },
};

export function startOfWeek(d: Date): Date {
  const x = new Date(d);
  const day = (x.getDay() + 6) % 7; // Monday = 0
  x.setHours(0, 0, 0, 0);
  x.setDate(x.getDate() - day);
  return x;
}
