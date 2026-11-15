import { Component, OnInit, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AccountService } from '../services/account.service';
import { CustomerService } from '../services/customer.service';
import { ACCOUNT_TYPES, AccountType } from '../model/account.model';
import { Customer } from '../model/customer.model';
import { httpErrorMessage } from '../utils/http-error';

@Component({
  selector: 'app-new-account',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './new-account.html',
})
export class NewAccount implements OnInit {
  protected readonly ACCOUNT_TYPES = ACCOUNT_TYPES;
  private fb = inject(FormBuilder);
  private router = inject(Router);
  private accountService = inject(AccountService);
  private customerService = inject(CustomerService);

  readonly customerId = input<string>(); // pré-sélection via ?customerId=

  protected readonly customers = signal<Customer[]>([]);
  protected readonly customersError = signal('');
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal('');

  protected readonly form = this.fb.group({
    type: this.fb.nonNullable.control<AccountType>('CURRENT-ACCOUNT', Validators.required),
    balance: this.fb.nonNullable.control(0, [Validators.required, Validators.min(0)]),
    customerId: this.fb.control<number | null>(null, Validators.required),
  });

  ngOnInit() {
    if (this.customerId()) this.form.controls.customerId.setValue(Number(this.customerId()));
    this.customerService.getCustomers().subscribe({
      next: (customers) => this.customers.set(customers),
      error: (err) => this.customersError.set(httpErrorMessage(err)),
    });
  }

  isInvalid(name: 'type' | 'balance' | 'customerId'): boolean {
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
    const { type, balance, customerId } = this.form.getRawValue();
    // L'id (UUID) et la date de création sont générés par ebank-service
    this.accountService.saveAccount({ type, balance, customerId: customerId! }).subscribe({
      next: (saved) => this.router.navigate(['/accounts', saved.id]),
      error: (err) => {
        this.saving.set(false);
        this.errorMessage.set(httpErrorMessage(err));
      },
    });
  }
}
