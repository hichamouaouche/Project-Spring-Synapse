import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API } from '../config/api.config';

@Injectable({ providedIn: 'root' })
export class ChatService {
  private http = inject(HttpClient);

  // Le bot renvoie une simple chaîne de caractères => responseType 'text'
  ask(query: string): Observable<string> {
    return this.http.get(API.chat, { params: { query }, responseType: 'text' });
  }
}
