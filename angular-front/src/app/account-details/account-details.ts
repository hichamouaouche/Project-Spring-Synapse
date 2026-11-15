import { Component, OnInit, inject, input, signal } from '@angular/core';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AccountService } from '../services/account.service';
import { Account, ACCOUNT_TYPES } from '../model/account.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';

@Component({
  selector: 'app-account-details',
  imports: [CurrencyPipe, DatePipe, RouterLink],
  templateUrl: './account-details.html',
})
export class AccountDetails implements OnInit {
  protected readonly RequestStatus = RequestStatus;
  private accountService = inject(AccountService);

  readonly id = input.required<string>(); // :id de la route /accounts/:id

  protected readonly state = signal<DataState<Account>>({ status: RequestStatus.LOADING });

  ngOnInit() {
    // GET /accounts/{id} : ebank-service appelle customer-service via OpenFeign pour remplir "customer"
    this.accountService.getAccount(this.id()).subscribe({
      next: (account) => this.state.set({ status: RequestStatus.SUCCESS, data: account }),
      error: (err) => this.state.set({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) }),
    });
  }

  typeLabel(type?: string): string {
    return ACCOUNT_TYPES.find((t) => t.value === type)?.label ?? type ?? '';
  }
}
