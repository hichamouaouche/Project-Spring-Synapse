import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { CustomerService } from '../services/customer.service';
import { httpErrorMessage } from '../utils/http-error';

@Component({
  selector: 'app-new-customer',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './new-customer.html',
})
export class NewCustomer {
  private fb = inject(FormBuilder);
  private router = inject(Router);
  private customerService = inject(CustomerService);

  protected readonly saving = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly form = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.minLength(2)]],
    email: ['', [Validators.required, Validators.email]],
  });

  isInvalid(name: 'name' | 'email'): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || control.dirty);
  }

  save() {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.errorMessage.set('');
    this.customerService.saveCustomer(this.form.getRawValue()).subscribe({
      next: () => this.router.navigate(['/customers']),
      error: (err) => {
        this.saving.set(false);
        this.errorMessage.set(httpErrorMessage(err));
      },
    });
  }
}
