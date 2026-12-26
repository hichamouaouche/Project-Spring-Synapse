import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { EMPTY, catchError, switchMap, timer } from 'rxjs';
import { AccountApplication, OnboardingService } from '../services/onboarding.service';
import { httpErrorMessage } from '../utils/http-error';

const LABEL = { PENDING: 'En attente', APPROVED: 'Accepté', REJECTED: 'Refusé' } as const;
const BADGE = { PENDING: 'text-bg-warning', APPROVED: 'text-bg-success', REJECTED: 'text-bg-danger' } as const;

@Component({
  selector: 'app-applications',
  imports: [DatePipe, FormsModule],
  templateUrl: './applications.html',
})
export class Applications {
  private service = inject(OnboardingService);
  protected readonly label = LABEL;
  protected readonly badge = BADGE;

  protected readonly items = signal<AccountApplication[] | null>(null);
  protected readonly pending = computed(() => this.items()?.filter((a) => a.status === 'PENDING').length ?? 0);
  protected readonly selected = signal<AccountApplication | null>(null);
  protected readonly saving = signal(false);
  protected readonly message = signal<{ type: 'success' | 'danger'; text: string } | null>(null);
  protected reason = '';
  /** Pièce du dossier ouvert, en URL locale au navigateur. */
  protected readonly documentUrl = signal('');
  protected readonly documentError = signal('');

  constructor() {
    inject(DestroyRef).onDestroy(() => this.releaseDocument());
    // Les nouveaux dossiers apparaissent sans recharger la page
    timer(0, 5000)
      .pipe(
        switchMap(() => this.service.all().pipe(catchError((err) => {
          this.message.set({ type: 'danger', text: httpErrorMessage(err) });
          return EMPTY;
        }))),
        takeUntilDestroyed(),
      )
      .subscribe((list) => this.items.set(list));
  }

  open(a: AccountApplication) {
    this.selected.set(a);
    this.reason = '';
    this.message.set(null);
    this.releaseDocument();
    if (!a.documentType) return;
    this.service.document(a.id).subscribe({
      next: (blob) => {
        if (this.selected()?.id === a.id) this.documentUrl.set(URL.createObjectURL(blob));
      },
      error: (err) => this.documentError.set(httpErrorMessage(err)),
    });
  }

  close() {
    this.selected.set(null);
    this.releaseDocument();
  }

  private releaseDocument() {
    if (this.documentUrl()) URL.revokeObjectURL(this.documentUrl());
    this.documentUrl.set('');
    this.documentError.set('');
  }

  decide(approved: boolean) {
    const a = this.selected();
    if (!a) return;
    if (!approved && !this.reason.trim()) {
      this.message.set({ type: 'danger', text: 'Un motif est obligatoire pour refuser.' });
      return;
    }
    this.saving.set(true);
    this.service.decide(a.id, approved, this.reason).subscribe({
      next: (done) => {
        this.saving.set(false);
        this.close();
        this.items.update((list) => list?.map((x) => (x.id === done.id ? done : x)) ?? null);
        this.message.set({ type: 'success', text: `Dossier de ${done.fullName} : ${LABEL[done.status].toLowerCase()}.` });
      },
      error: (err) => {
        this.saving.set(false);
        this.message.set({ type: 'danger', text: httpErrorMessage(err) });
      },
    });
  }
}
