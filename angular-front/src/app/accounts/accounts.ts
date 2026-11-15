import { Component, computed, inject, input, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AccountService } from '../services/account.service';
import { CustomerService } from '../services/customer.service';
import { Account, ACCOUNT_TYPES } from '../model/account.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { AuthService } from '../services/auth.service';

@Component({
  imports: [CurrencyPipe, DatePipe, RouterLink],
  selector: 'app-accounts',
  styleUrl: './accounts.css',
  templateUrl: './accounts.html',
})
export class Accounts {
  protected readonly RequestStatus = RequestStatus;
  protected readonly ACCOUNT_TYPES = ACCOUNT_TYPES;
  private accountService = inject(AccountService);
  private customerService = inject(CustomerService);
  protected readonly auth = inject(AuthService);

  // Paramètre d'URL optionnel : /accounts?customerId=1 (grâce à withComponentInputBinding)
  readonly customerId = input<string>();

  protected readonly state = signal<DataState<Account[]>>({ status: RequestStatus.LOADING });
  protected readonly customerNames = signal(new Map<number, string>());
  protected readonly keyword = signal('');
  protected readonly type = signal('');

  // Liste filtrée recalculée automatiquement quand un signal change
  protected readonly filteredAccounts = computed(() => {
    const keyword = this.keyword().trim().toLowerCase();
    const type = this.type();
    const customerId = this.customerId();
    return (this.state().data ?? []).filter(
      (a) =>
        (!type || a.type === type) &&
        (!customerId || String(a.customerId) === customerId) &&
        (!keyword ||
          a.id?.toLowerCase().includes(keyword) ||
          this.customerName(a.customerId).toLowerCase().includes(keyword)),
    );
  });

  protected readonly totalBalance = computed(() =>
    this.filteredAccounts().reduce((sum, a) => sum + (a.balance ?? 0), 0),
  );

  constructor() {
    this.load();
  }

  load() {
    this.state.set({ status: RequestStatus.LOADING });
    this.accountService.getAccounts().subscribe({
      next: (accounts) => this.state.set({ status: RequestStatus.SUCCESS, data: accounts }),
      error: (err) => this.state.set({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) }),
    });
    // Les noms des clients sont un "plus" : si customer-service est down, on affiche juste l'id
    this.customerService.getCustomers().subscribe({
      next: (customers) => this.customerNames.set(new Map(customers.map((c) => [c.id!, c.name ?? '']))),
      error: () => this.customerNames.set(new Map()),
    });
  }

  customerName(id?: number): string {
    if (id == null) return '';
    return this.customerNames().get(id) ?? `Client #${id}`;
  }

  typeLabel(type?: string): string {
    return ACCOUNT_TYPES.find((t) => t.value === type)?.label ?? type ?? '';
  }

  resetFilters() {
    this.keyword.set('');
    this.type.set('');
  }
}
