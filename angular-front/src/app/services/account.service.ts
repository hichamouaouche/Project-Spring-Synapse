import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API } from '../config/api.config';
import { Account } from '../model/account.model';

@Injectable({ providedIn: 'root' })
export class AccountService {
  private http = inject(HttpClient);

  getAccounts(): Observable<Account[]> {
    return this.http.get<Account[]>(API.accounts);
  }

  getAccount(id: string): Observable<Account> {
    return this.http.get<Account>(`${API.accounts}/${id}`);
  }

  saveAccount(account: Account): Observable<Account> {
    return this.http.post<Account>(API.accounts, account);
  }
}
