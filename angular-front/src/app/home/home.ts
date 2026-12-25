import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { EMPTY, catchError, forkJoin, map, of, startWith, switchMap } from 'rxjs';
import { AccountService } from '../services/account.service';
import { CustomerService } from '../services/customer.service';
import { CreditService } from '../services/credit.service';
import { Account } from '../model/account.model';
import { Customer } from '../model/customer.model';
import { CreditRequest, STATUS_LABEL } from '../model/credit.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { statusBadge } from '../utils/credit-format';
import { AuthService } from '../services/auth.service';
import { RealtimeService } from '../services/realtime.service';

type HomeData = { accounts: Account[]; customers: Customer[] };

@Component({
  selector: 'app-home',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './home.html',
  styleUrl: './home.css',
})
export class Home {
  protected readonly RequestStatus = RequestStatus;
  protected readonly statusLabel = STATUS_LABEL;
  protected readonly badge = statusBadge;
  private accountService = inject(AccountService);
  private customerService = inject(CustomerService);
  private creditService = inject(CreditService);
  protected readonly auth = inject(AuthService);
  private realtime = inject(RealtimeService);
  protected readonly today = new Date();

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

  // Espace client : ses demandes les plus récentes (le serveur ne renvoie que les siennes)
  protected readonly mine = toSignal(
    // temps réel : la liste est relue à chaque événement (switchMap : seul le dernier résultat compte)
    this.realtime.creditChanged$.pipe(
      startWith(undefined),
      switchMap(() => (this.auth.isClient() ? this.creditService.mine() : of<CreditRequest[]>([])).pipe(
        catchError(() => EMPTY), // erreur ponctuelle : on garde la liste déjà affichée
      )),
      map((list) => [...list].sort((a, b) => b.submittedAt.localeCompare(a.submittedAt))),
      catchError(() => of<CreditRequest[]>([])),
    ),
    { initialValue: [] as CreditRequest[] },
  );
  protected readonly recent = computed(() => this.mine().slice(0, 4));
  protected readonly pendingCount = computed(() => this.mine().filter((c) => c.status === 'PENDING').length);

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
