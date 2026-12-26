import { Component, computed, inject, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CreditService } from '../services/credit.service';
import { RealtimeService } from '../services/realtime.service';
import { AuthService } from '../services/auth.service';
import { CreditRequest, CreditStats, STATUS_LABEL } from '../model/credit.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { formatDuration, statusBadge } from '../utils/credit-format';
import { donutArcs, smoothPath } from '../utils/chart';

type DashData = { stats: CreditStats; credits: CreditRequest[] };

const W = 640, H = 380, PAD = { l: 44, r: 14, t: 16, b: 34 };

@Component({
  selector: 'app-dashboard',
  imports: [FormsModule, CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './dashboard.html',
  styleUrl: './dashboard.css',
})
export class Dashboard {
  protected readonly RequestStatus = RequestStatus;
  protected readonly format = formatDuration;
  protected readonly badge = statusBadge;
  protected readonly statusLabel = STATUS_LABEL;
  protected readonly auth = inject(AuthService);
  private creditService = inject(CreditService);
  private realtime = inject(RealtimeService);

  protected readonly state = signal<DataState<DashData>>({ status: RequestStatus.LOADING });
  protected from = '';
  protected to = '';
  protected readonly W = W;
  protected readonly H = H;

  constructor() {
    this.load();
    // Temps réel : une demande créée ou décidée (ici, Telegram, autre conseiller…) recharge la liste sans clignotement
    this.realtime.creditChanged$.pipe(takeUntilDestroyed()).subscribe(() => this.load(true));
  }

  load(silent = false) {
    if (!silent) this.state.set({ status: RequestStatus.LOADING });
    const period = { from: this.from, to: this.to };
    forkJoin({ stats: this.creditService.stats(period), credits: this.creditService.all(period) }).subscribe({
      next: (data) => this.state.set({ status: RequestStatus.SUCCESS, data }),
      error: (err) => { if (!silent) this.state.set({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) }); },
    });
  }

  reset() {
    this.from = '';
    this.to = '';
    this.load();
  }

  protected readonly stats = computed(() => this.state().data?.stats ?? null);
  private readonly credits = computed(() => this.state().data?.credits ?? []);

  protected readonly latest = computed(() =>
    [...this.credits()].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt)).slice(0, 6));
  protected readonly toProcess = computed(() =>
    this.credits().filter((c) => c.status === 'PENDING' && !c.firstApprovedBy).sort((a, b) => a.submittedAt.localeCompare(b.submittedAt)).slice(0, 5));

  protected readonly volume = computed(() => {
    const list = this.credits();
    const sum = (f: (c: CreditRequest) => boolean) => list.filter(f).reduce((s, c) => s + c.amount, 0);
    return { requested: sum(() => true), accepted: sum((c) => c.status === 'ACCEPTED') };
  });

  protected pct(n: number): number {
    const t = this.stats()?.total ?? 0;
    return t ? Math.round((n / t) * 100) : 0;
  }

  // ---- Courbe : demandes déposées par jour (période choisie, sinon 14 derniers jours) ----
  protected readonly series = computed(() => {
    const list = this.credits();
    const end = this.to ? new Date(this.to + 'T00:00:00') : new Date();
    end.setHours(0, 0, 0, 0);
    let start = this.from ? new Date(this.from + 'T00:00:00') : new Date(end.getTime() - 13 * 86400000);
    const maxDays = 31; // au-delà, la courbe devient illisible : on garde les 31 derniers jours de la période
    if ((end.getTime() - start.getTime()) / 86400000 > maxDays - 1) start = new Date(end.getTime() - (maxDays - 1) * 86400000);
    const counts = new Map<string, number>();
    for (const c of list) {
      const d = new Date(c.submittedAt);
      const key = `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
      counts.set(key, (counts.get(key) ?? 0) + 1);
    }
    const days: { date: Date; n: number }[] = [];
    for (let t = start.getTime(); t <= end.getTime(); t += 86400000) {
      const d = new Date(t);
      days.push({ date: d, n: counts.get(`${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`) ?? 0 });
    }
    return days;
  });

  protected readonly chart = computed(() => {
    const days = this.series();
    const max = Math.max(4, ...days.map((d) => d.n));
    const top = Math.ceil(max / 4) * 4;
    const iw = W - PAD.l - PAD.r, ih = H - PAD.t - PAD.b;
    const pts = days.map((d, i) => ({
      x: +(PAD.l + (days.length === 1 ? iw / 2 : (i / (days.length - 1)) * iw)).toFixed(1),
      y: +(PAD.t + ih - (d.n / top) * ih).toFixed(1),
    }));
    const line = smoothPath(pts);
    const area = pts.length > 1 ? `${line} L${pts[pts.length - 1].x},${PAD.t + ih} L${pts[0].x},${PAD.t + ih} Z` : '';
    const ticks = [0, 1, 2, 3, 4].map((i) => ({ v: (top / 4) * i, y: +(PAD.t + ih - (i / 4) * ih).toFixed(1) }));
    const step = Math.max(1, Math.ceil(days.length / 7));
    const labels = days.map((d, i) => ({ i, x: pts[i].x, text: `${d.date.getDate().toString().padStart(2, '0')}/${(d.date.getMonth() + 1).toString().padStart(2, '0')}` }))
      .filter((l) => l.i % step === 0 || l.i === days.length - 1);
    const peak = pts.reduce((b, p, i) => (days[i].n > days[b].n ? i : b), 0);
    return { line, area, ticks, labels, pts, peak: days[peak].n > 0 ? { ...pts[peak], n: days[peak].n } : null, base: PAD.t + ih, l: PAD.l, r: W - PAD.r };
  });

  // ---- Anneau : répartition des décisions ----
  protected readonly donut = computed(() => {
    const s = this.stats();
    const items = [
      { label: 'Acceptées', value: s?.accepted ?? 0, color: '#2bb673' },
      { label: 'En attente', value: s?.pending ?? 0, color: '#29b6f6' },
      { label: 'Refusées', value: s?.refused ?? 0, color: '#f0616d' },
    ];
    return { items, arcs: donutArcs(items, 74, 100, 100) };
  });
}
