import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { API } from '../config/api.config';
import { AppNotification } from '../model/credit.model';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private http = inject(HttpClient);

  readonly items = signal<AppNotification[]>([]);
  readonly unread = computed(() => this.items().filter((n) => !n.read).length);

  /** Recharge les notifications du client connecté (le badge du menu en dépend). */
  refresh(): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>(`${API.notifications}/me`).pipe(tap((list) => this.items.set(list)));
  }

  markRead(id: string): Observable<AppNotification> {
    return this.http
      .put<AppNotification>(`${API.notifications}/${id}/read`, {})
      .pipe(tap((n) => this.items.update((list) => list.map((x) => (x.id === n.id ? n : x)))));
  }
}
