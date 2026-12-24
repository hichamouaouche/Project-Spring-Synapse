import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { CurrencyPipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, map, of } from 'rxjs';
import { AccountService } from '../services/account.service';
import { CustomerService } from '../services/customer.service';
import { Account } from '../model/account.model';
import { Customer } from '../model/customer.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { AuthService } from '../services/auth.service';

type HomeData = { accounts: Account[]; customers: Customer[] };

@Component({
  selector: 'app-home',
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './home.html',
  styleUrl: './home.css',
})
export class Home {
  protected readonly RequestStatus = RequestStatus;
  private accountService = inject(AccountService);
  private customerService = inject(CustomerService);
  protected readonly auth = inject(AuthService);

  // forkJoin : on attend les deux réponses (comptes + clients) en parallèle
  // (réservé au conseiller : un client n'a pas accès aux comptes et clients de la banque)
  protected readonly state = toSignal(
    (this.auth.isAdvisor()
      ? forkJoin({
          accounts: this.accountService.getAccounts(),
          customers: this.customerService.getCustomers(),
        })
      : of<HomeData>({ accounts: [], customers: [] })
    ).pipe(
      map((data): DataState<HomeData> => ({ status: RequestStatus.SUCCESS, data })),
      catchError((err) => of<DataState<HomeData>>({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) })),
    ),
    { initialValue: { status: RequestStatus.LOADING } as DataState<HomeData> },
  );

  protected readonly stats = computed(() => {
    const data = this.state().data;
    if (!data) return null;
    const accounts = data.accounts;
    return {
      customers: data.customers.length,
      accounts: accounts.length,
      totalBalance: accounts.reduce((sum, a) => sum + (a.balance ?? 0), 0),
      current: accounts.filter((a) => a.type === 'CURRENT-ACCOUNT').length,
      saving: accounts.filter((a) => a.type === 'SAVING-ACCOUNT').length,
    };
  });
}
