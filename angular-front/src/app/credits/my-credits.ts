import { Component, computed, inject, input, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CreditService } from '../services/credit.service';
import { RealtimeService } from '../services/realtime.service';
import { CreditRequest, STATUS_LABEL } from '../model/credit.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { statusBadge } from '../utils/credit-format';

@Component({
  selector: 'app-my-credits',
  imports: [ReactiveFormsModule, CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './my-credits.html',
})
export class MyCredits {
  protected readonly RequestStatus = RequestStatus;
  protected readonly statusLabel = STATUS_LABEL;
  protected readonly badge = statusBadge;
  private fb = inject(FormBuilder);
  private creditService = inject(CreditService);
  private realtime = inject(RealtimeService);

  protected readonly state = signal<DataState<CreditRequest[]>>({ status: RequestStatus.LOADING });

  /** Recherche rapide de la barre du haut (paramètre d'URL ?q=) : référence, et client pour le conseiller. */
  readonly q = input<string>('');
  protected readonly rows = computed(() => {
    const term = (this.q() ?? '').trim().toLowerCase();
    const list = this.state().data ?? [];
    if (!term) return list;
    return list.filter((c) => c.reference.toLowerCase().includes(term));
  });
  protected readonly saving = signal(false);
  protected readonly confirming = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly created = signal<CreditRequest | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    amount: [50000, [Validators.required, Validators.min(1000), Validators.max(5_000_000)]],
    durationMonths: [24, [Validators.required, Validators.min(6), Validators.max(360)]],
  });

  constructor() {
    this.load();
    // Temps réel : une demande créée ou décidée (ici, Telegram, autre conseiller…) recharge la liste sans clignotement
    this.realtime.creditChanged$.pipe(takeUntilDestroyed()).subscribe(() => this.load(true));
  }

  load(_silent = false) {
    this.creditService.mine().subscribe({
      next: (list) => this.state.set({ status: RequestStatus.SUCCESS, data: list }),
      error: (err) => this.state.set({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) }),
    });
  }

  isInvalid(name: 'amount' | 'durationMonths'): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || c.dirty);
  }

  /** Étape 1 : récapitulatif ; le dépôt n'est envoyé qu'après confirmation explicite. */
  review() {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.errorMessage.set('');
    this.created.set(null);
    this.confirming.set(true);
  }

  cancel() {
    this.confirming.set(false);
  }

  /** Étape 2 : confirmation -> dépôt. */
  confirm() {
    const { amount, durationMonths } = this.form.getRawValue();
    this.saving.set(true);
    this.creditService.submit(amount, durationMonths).subscribe({
      next: (r) => {
        this.saving.set(false);
        this.confirming.set(false);
        this.created.set(r);
        this.load();
      },
      error: (err) => {
        this.saving.set(false);
        this.confirming.set(false);
        this.errorMessage.set(httpErrorMessage(err));
      },
    });
  }
}
