import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API } from '../config/api.config';
import { TelegramLinkCode, TelegramLinkStatus } from '../model/credit.model';

@Injectable({ providedIn: 'root' })
export class TelegramService {
  private http = inject(HttpClient);

  status(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>(`${API.telegram}/link`);
  }

  createCode(): Observable<TelegramLinkCode> {
    return this.http.post<TelegramLinkCode>(`${API.telegram}/link-code`, {});
  }

  unlink(): Observable<void> {
    return this.http.delete<void>(`${API.telegram}/link`);
  }
}
