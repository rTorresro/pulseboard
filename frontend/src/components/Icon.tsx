import type { SVGProps, ReactNode } from 'react';

interface SProps extends Omit<SVGProps<SVGSVGElement>, 'children'> {
  d?: string;
  size?: number;
  sw?: number;
  fill?: string;
  children?: ReactNode;
}

function S({ d, size = 18, sw = 1.7, fill = 'none', children, ...rest }: SProps) {
  return (
    <svg
      width={size} height={size} viewBox="0 0 24 24"
      fill={fill} stroke="currentColor"
      strokeWidth={sw} strokeLinecap="round" strokeLinejoin="round"
      {...rest}
    >
      {children ?? (d ? <path d={d} /> : null)}
    </svg>
  );
}

export type IconProps = Omit<SProps, 'd' | 'children'>;

export const Pulse = (p: IconProps) => <S {...p}><path d="M3 12h4l2.5-7 4 14 2.5-7H21" /></S>;
export const Grid = (p: IconProps) => <S {...p}><rect x="3" y="3" width="7" height="7" rx="1.5" /><rect x="14" y="3" width="7" height="7" rx="1.5" /><rect x="3" y="14" width="7" height="7" rx="1.5" /><rect x="14" y="14" width="7" height="7" rx="1.5" /></S>;
export const Calendar = (p: IconProps) => <S {...p}><rect x="3" y="4.5" width="18" height="16" rx="2" /><path d="M3 9h18M8 2.5v4M16 2.5v4" /></S>;
export const Chart = (p: IconProps) => <S {...p}><path d="M3 3v18h18" /><path d="M7 14l3.5-4 3 2.5L21 6" /></S>;
export const Flame = (p: IconProps) => <S {...p}><path d="M12 22c3.7 0 6-2.4 6-5.8 0-3.6-3-5.2-3.5-8.7-2 2-3 3.5-3 5.5-1.2-.6-1.5-2-1.3-3.5C7.5 6.7 6 9.4 6 12.4 6 16.5 8.4 22 12 22Z" /></S>;
export const Bolt = (p: IconProps) => <S {...p}><path d="M13 2 4 14h7l-1 8 9-12h-7l1-8Z" /></S>;
export const Check = (p: IconProps) => <S {...p}><path d="M20 6 9 17l-5-5" /></S>;
export const CheckCircle = (p: IconProps) => <S {...p}><circle cx="12" cy="12" r="9" /><path d="M8.5 12.5l2.5 2.5 4.5-5" /></S>;
export const X = (p: IconProps) => <S {...p}><path d="M18 6 6 18M6 6l12 12" /></S>;
export const Plus = (p: IconProps) => <S {...p}><path d="M12 5v14M5 12h14" /></S>;
export const Clock = (p: IconProps) => <S {...p}><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3.5 2" /></S>;
export const Target = (p: IconProps) => <S {...p}><circle cx="12" cy="12" r="9" /><circle cx="12" cy="12" r="5" /><circle cx="12" cy="12" r="1.4" fill="currentColor" stroke="none" /></S>;
export const Trend = (p: IconProps) => <S {...p}><path d="M3 17l6-6 4 4 8-8" /><path d="M17 7h4v4" /></S>;
export const Alert = (p: IconProps) => <S {...p}><path d="M12 9v4M12 17h.01" /><path d="M10.3 3.9 2 18a2 2 0 0 0 1.7 3h16.6a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z" /></S>;
export const Info = (p: IconProps) => <S {...p}><circle cx="12" cy="12" r="9" /><path d="M12 11v5M12 7.5h.01" /></S>;
export const Sparkle = (p: IconProps) => <S {...p}><path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3Z" /></S>;
export const Star = (p: IconProps) => <S fill="currentColor" {...p}><path d="M12 3.5l2.6 5.3 5.9.85-4.25 4.15 1 5.85L12 16.9 6.75 19.6l1-5.85L3.5 9.65l5.9-.85L12 3.5Z" /></S>;
export const StarO = (p: IconProps) => <S {...p}><path d="M12 3.5l2.6 5.3 5.9.85-4.25 4.15 1 5.85L12 16.9 6.75 19.6l1-5.85L3.5 9.65l5.9-.85L12 3.5Z" /></S>;
export const Logout = (p: IconProps) => <S {...p}><path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3" /><path d="M10 17l-5-5 5-5M4 12h11" /></S>;
export const ChevronRight = (p: IconProps) => <S {...p}><path d="M9 6l6 6-6 6" /></S>;
export const ChevronLeft = (p: IconProps) => <S {...p}><path d="M15 6l-6 6 6 6" /></S>;
export const Arrow = (p: IconProps) => <S {...p}><path d="M5 12h14M13 6l6 6-6 6" /></S>;
