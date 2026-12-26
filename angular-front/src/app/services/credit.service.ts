import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API } from '../config/api.config';
import { AuditEntry, CreditRequest, CreditStats, CreditStatus } from '../model/credit.model';

export interface PeriodFilter {
  from?: string; // AAAA-MM-JJ
  to?: string;
}

@Injectable({ providedIn: 'root' })
export class CreditService {
  private http = inject(HttpClient);

  submit(amount: number, durationMonths: number): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(API.credits, { amount, durationMonths });
  }

  mine(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${API.credits}/me`);
  }

  all(period: PeriodFilter, status?: CreditStatus | ''): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(API.credits, { params: this.params(period, status) });
  }

  decide(reference: string, decision: 'ACCEPTED' | 'REFUSED', reason: string): Observable<CreditRequest> {
    return this.http.put<CreditRequest>(`${API.credits}/${reference}/decision`, { decision, reason });
  }

  /** Montant à partir duquel une seconde validation est exigée (personnel uniquement). */
  policy(): Observable<{ secondApprovalThreshold: number }> {
    return this.http.get<{ secondApprovalThreshold: number }>(`${API.credits}/policy`);
  }

  stats(period: PeriodFilter): Observable<CreditStats> {
    return this.http.get<CreditStats>(`${API.credits}/stats`, { params: this.params(period) });
  }

  history(reference: string): Observable<AuditEntry[]> {
    return this.http.get<AuditEntry[]>(`${API.audit}/${reference}`);
  }

  private params(period: PeriodFilter, status?: CreditStatus | ''): HttpParams {
    let p = new HttpParams();
    if (period.from) p = p.set('from', period.from);
    if (period.to) p = p.set('to', period.to);
    if (status) p = p.set('status', status);
    return p;
  }
}
