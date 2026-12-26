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

  protected readonly form = this.fb.nonNullable.group({
    phone: ['', [Validators.required, Validators.pattern(/^\+?[0-9 ]{9,17}$/)]],
    cin: ['', [Validators.required, Validators.pattern(/^[A-Za-z]{1,2}[0-9]{4,8}$/)]],
    birthDate: ['', Validators.required],
    address: ['', [Validators.required, Validators.maxLength(200)]],
    consent: [false, Validators.requiredTrue],
  });

  constructor() {
    // La décision de l'administrateur apparaît sans recharger la page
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

  submit() {
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.errorMessage.set('');
    this.service.submit(this.form.getRawValue()).subscribe({
      next: (a) => {
        this.saving.set(false);
        this.editing.set(false);
        this.application.set(a);
      },
      error: (err) => {
        this.saving.set(false);
        this.errorMessage.set(httpErrorMessage(err));
      },
    });
  }
}
