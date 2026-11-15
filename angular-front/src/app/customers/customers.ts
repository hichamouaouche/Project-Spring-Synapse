import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CustomerService } from '../services/customer.service';
import { AccountService } from '../services/account.service';
import { Customer } from '../model/customer.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { AuthService } from '../services/auth.service';

@Component({
  selector: 'app-customers',
  imports: [RouterLink],
  templateUrl: './customers.html',
})
export class Customers {
  protected readonly RequestStatus = RequestStatus;
  private customerService = inject(CustomerService);
  private accountService = inject(AccountService);
  protected readonly auth = inject(AuthService);

  protected readonly state = signal<DataState<Customer[]>>({ status: RequestStatus.LOADING });
  protected readonly accountsCount = signal(new Map<number, number>());
  protected readonly keyword = signal('');

  protected readonly filteredCustomers = computed(() => {
    const keyword = this.keyword().trim().toLowerCase();
    return (this.state().data ?? []).filter(
      (c) => !keyword || c.name?.toLowerCase().includes(keyword) || c.email?.toLowerCase().includes(keyword),
    );
  });

  constructor() {
    this.load();
  }

  load() {
    this.state.set({ status: RequestStatus.LOADING });
    this.customerService.getCustomers().subscribe({
      next: (customers) => this.state.set({ status: RequestStatus.SUCCESS, data: customers }),
      error: (err) => this.state.set({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) }),
    });
    // Nombre de comptes par client (optionnel : ignoré si ebank-service est down)
    this.accountService.getAccounts().subscribe({
      next: (accounts) => {
        const counts = new Map<number, number>();
        accounts.forEach((a) => counts.set(a.customerId!, (counts.get(a.customerId!) ?? 0) + 1));
        this.accountsCount.set(counts);
      },
      error: () => this.accountsCount.set(new Map()),
    });
  }
}
