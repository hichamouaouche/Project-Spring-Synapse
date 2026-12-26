import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { EMPTY, catchError, switchMap, timer } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { AccountApplication, OnboardingService } from '../services/onboarding.service';
import { httpErrorMessage } from '../utils/http-error';

@Component({
  selector: 'app-account-opening',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './account-opening.html',
})
export class AccountOpening {
  protected readonly auth = inject(AuthService);
  private service = inject(OnboardingService);
  private router = inject(Router);
  private fb = inject(FormBuilder);

  /** undefined : chargement ; null : aucun dossier. */
  protected readonly application = signal<AccountApplication | null | undefined>(undefined);
  protected readonly editing = signal(false);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal('');
  protected readonly document = signal<File | null>(null);
  protected readonly documentError = signal('');

  protected readonly form = this.fb.nonNullable.group({
    phone: ['', [Validators.required, Validators.pattern(/^\+?[0-9 ]{9,17}$/)]],
    cin: ['', [Validators.required, Validators.pattern(/^[A-Za-z]{1,2}[0-9]{4,8}$/)]],
    birthDate: ['', Validators.required],
    address: ['', [Validators.required, Validators.maxLength(200)]],
    consent: [false, Validators.requiredTrue],
  });

  constructor() {
    // La décision de l'agent conformité apparaît sans recharger la page
    timer(0, 5000)
      .pipe(
        switchMap(() => this.service.mine().pipe(catchError(() => EMPTY))),
        takeUntilDestroyed(),
      )
      .subscribe((a) => {
        this.application.set(a);
        if (a?.status === 'APPROVED') void this.activate();
      });
  }

  private async activate() {
    await this.auth.refreshRoles();
    if (this.auth.isClient()) await this.router.navigateByUrl('/');
  }

  invalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.invalid && c.touched;
  }

  choose(event: Event) {
    const file = (event.target as HTMLInputElement).files?.[0] ?? null;
    const ok = !!file && ['image/jpeg', 'image/png', 'application/pdf'].includes(file.type) && file.size <= 2 * 1024 * 1024;
    this.document.set(ok ? file : null);
    this.documentError.set(file && !ok ? 'Choisissez un fichier JPEG, PNG ou PDF de 2 Mo au maximum.' : '');
  }

  submit() {
    this.form.markAllAsTouched();
    const file = this.document();
    if (this.form.invalid || !file) return;
    this.saving.set(true);
    this.errorMessage.set('');
    this.service.submit(this.form.getRawValue(), file).subscribe({
      next: (a) => {
        this.saving.set(false);
        this.editing.set(false);
        this.document.set(null);
        this.application.set(a);
      },
      error: (err) => {
        this.saving.set(false);
        this.errorMessage.set(httpErrorMessage(err));
      },
    });
  }
}
