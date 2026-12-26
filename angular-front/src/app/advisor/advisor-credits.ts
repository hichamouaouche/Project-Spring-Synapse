import { Component, computed, inject, input, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CreditService } from '../services/credit.service';
import { RealtimeService } from '../services/realtime.service';
import { AuditEntry, CreditRequest, CreditStatus, STATUS_LABEL } from '../model/credit.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { statusBadge } from '../utils/credit-format';
import { AuthService } from '../services/auth.service';

@Component({
  selector: 'app-advisor-credits',
  imports: [FormsModule, CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './advisor-credits.html',
})
export class AdvisorCredits {
  protected readonly RequestStatus = RequestStatus;
  protected readonly statusLabel = STATUS_LABEL;
  protected readonly badge = statusBadge;
  private creditService = inject(CreditService);
  private realtime = inject(RealtimeService);
  protected readonly auth = inject(AuthService);
  /** Seuil des "quatre yeux" (fixé par le serveur). */
  protected readonly threshold = signal<number | null>(null);

  protected readonly state = signal<DataState<CreditRequest[]>>({ status: RequestStatus.LOADING });

  /** Recherche rapide de la barre du haut (paramètre d'URL ?q=) : référence, et client pour le conseiller. */
  readonly q = input<string>('');
  protected readonly rows = computed(() => {
    const term = (this.q() ?? '').trim().toLowerCase();
    const all = this.state().data ?? [];
    // l'analyste ne voit que les gros crédits passés par un conseiller
    const list = this.auth.isAnalyst() ? all.filter((c) => !!c.firstApprovedBy) : all;
    const found = term
      ? list.filter((c) => c.reference.toLowerCase().includes(term) || c.customerName.toLowerCase().includes(term))
      : list;
    // l'analyste voit d'abord les demandes qui attendent sa validation
    return this.auth.isAnalyst() ? [...found].sort((a, b) => Number(this.actionable(b)) - Number(this.actionable(a))) : found;
  });

  /** La personne connectée peut-elle agir sur cette demande ? (le serveur revérifie) */
  protected actionable(c: CreditRequest): boolean {
    return c.status === 'PENDING' && (this.auth.isAnalyst() ? !!c.firstApprovedBy : !c.firstApprovedBy);
  }

  protected needsSecondApproval(c: CreditRequest): boolean {
    const t = this.threshold();
    return !this.auth.isAnalyst() && t !== null && c.amount >= t;
  }
  protected status: CreditStatus | '' = '';
  protected from = '';
  protected to = '';

  // Panneau de traitement / d'historique de la demande sélectionnée
  protected readonly selected = signal<CreditRequest | null>(null);
  protected readonly panel = signal<'decide' | 'history'>('decide');
  protected decision: 'ACCEPTED' | 'REFUSED' = 'ACCEPTED';
  protected reason = '';
  protected readonly saving = signal(false);
  protected readonly message = signal<{ type: 'success' | 'danger'; text: string } | null>(null);
  protected readonly history = signal<AuditEntry[] | null>(null);
  protected readonly historyError = signal('');

  constructor() {
    this.load();
    this.creditService.policy().subscribe({ next: (p) => this.threshold.set(p.secondApprovalThreshold), error: () => undefined });
    // Temps réel : une demande créée ou décidée (ici, Telegram, autre conseiller…) recharge la liste sans clignotement
    this.realtime.creditChanged$.pipe(takeUntilDestroyed()).subscribe(() => this.load(true));
  }

  load(silent = false) {
    if (!silent) this.state.set({ status: RequestStatus.LOADING });
    this.creditService.all({ from: this.from, to: this.to }, this.status).subscribe({
      next: (list) => {
        this.state.set({ status: RequestStatus.SUCCESS, data: list });
        // la demande ouverte dans le panneau a pu changer entre-temps (décidée par un collègue)
        const open = this.selected();
        const fresh = open && list.find((c) => c.reference === open.reference);
        if (fresh && (fresh.status !== open.status || fresh.firstApprovedBy !== open.firstApprovedBy)) this.selected.set(fresh);
      },
      error: (err) => { if (!silent) this.state.set({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) }); },
    });
  }

  reset() {
    this.status = '';
    this.from = '';
    this.to = '';
    this.load();
  }

  open(request: CreditRequest, panel: 'decide' | 'history') {
    this.selected.set(request);
    this.panel.set(panel);
    this.message.set(null);
    this.decision = 'ACCEPTED';
    this.reason = '';
    if (panel === 'history') {
      this.history.set(null);
      this.historyError.set('');
      this.creditService.history(request.reference).subscribe({
        next: (h) => this.history.set(h),
        error: (err) => this.historyError.set(httpErrorMessage(err)),
      });
    }
  }

  close() {
    this.selected.set(null);
  }

  save() {
    const request = this.selected();
    if (!request) return;
    if (this.decision === 'REFUSED' && !this.reason.trim()) {
      this.message.set({ type: 'danger', text: 'Un motif est obligatoire pour refuser une demande.' });
      return;
    }
    this.saving.set(true);
    this.creditService.decide(request.reference, this.decision, this.reason).subscribe({
      next: (r) => {
        this.saving.set(false);
        const outcome = r.status === 'PENDING' ? "accord enregistré, en attente de l'analyste risque" : STATUS_LABEL[r.status].toLowerCase();
        this.message.set({ type: 'success', text: `Demande ${r.reference} : ${outcome}.` });
        this.selected.set(null);
        this.load();
      },
      error: (err) => {
        this.saving.set(false);
        this.message.set({ type: 'danger', text: httpErrorMessage(err) });
      },
    });
  }
}
