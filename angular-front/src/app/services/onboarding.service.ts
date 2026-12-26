import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API } from '../config/api.config';

export interface ApplicationForm {
  phone: string;
  cin: string;
  address: string;
  birthDate: string;
  consent: boolean;
}

export interface AccountApplication extends Omit<ApplicationForm, 'consent'> {
  id: string;
  fullName: string;
  email: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  rejectionReason?: string;
  submittedAt: string;
  decidedAt?: string;
  decidedBy?: string;
}

@Injectable({ providedIn: 'root' })
export class OnboardingService {
  private http = inject(HttpClient);

  /** null tant qu'aucun dossier n'a été déposé (réponse 204). */
  mine(): Observable<AccountApplication | null> {
    return this.http.get<AccountApplication | null>(`${API.onboarding}/me`);
  }

  submit(form: ApplicationForm): Observable<AccountApplication> {
    return this.http.post<AccountApplication>(`${API.onboarding}/me`, form);
  }

  all(): Observable<AccountApplication[]> {
    return this.http.get<AccountApplication[]>(`${API.onboarding}/admin/applications`);
  }

  decide(id: string, approved: boolean, reason: string): Observable<AccountApplication> {
    return this.http.put<AccountApplication>(`${API.onboarding}/admin/applications/${id}/decision`, { approved, reason });
  }
}
