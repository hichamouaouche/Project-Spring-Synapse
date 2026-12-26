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
  documentType?: string;
}

@Injectable({ providedIn: 'root' })
export class OnboardingService {
  private http = inject(HttpClient);

  /** null tant qu'aucun dossier n'a été déposé (réponse 204). */
  mine(): Observable<AccountApplication | null> {
    return this.http.get<AccountApplication | null>(`${API.onboarding}/me`);
  }

  /** Formulaire et pièce d'identité en une seule requête multipart. */
  submit(form: ApplicationForm, document: File): Observable<AccountApplication> {
    const body = new FormData();
    for (const [name, value] of Object.entries(form)) body.append(name, String(value));
    body.append('document', document);
    return this.http.post<AccountApplication>(`${API.onboarding}/me`, body);
  }

  /** Lue par HttpClient pour que le jeton soit envoyé (un <img src> ne le ferait pas). */
  document(id: string): Observable<Blob> {
    return this.http.get(`${API.onboarding}/admin/applications/${id}/document`, { responseType: 'blob' });
  }

  all(): Observable<AccountApplication[]> {
    return this.http.get<AccountApplication[]>(`${API.onboarding}/admin/applications`);
  }

  decide(id: string, approved: boolean, reason: string): Observable<AccountApplication> {
    return this.http.put<AccountApplication>(`${API.onboarding}/admin/applications/${id}/decision`, { approved, reason });
  }
}
