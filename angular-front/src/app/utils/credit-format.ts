import { CreditStatus } from '../model/credit.model';

export function statusBadge(status: CreditStatus): string {
  return { PENDING: 'text-bg-warning', ACCEPTED: 'text-bg-success', REFUSED: 'text-bg-danger' }[status];
}

// 125 s -> "2 min 5 s"
export function formatDuration(seconds: number | null | undefined): string {
  if (seconds === null || seconds === undefined) return 'n/a';
  if (seconds < 60) return `${seconds} s`;
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = seconds % 60;
  return h > 0 ? `${h} h ${m} min` : `${m} min ${s} s`;
}
