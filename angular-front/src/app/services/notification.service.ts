import { Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { API } from '../config/api.config';
import { AppNotification } from '../model/credit.model';
import { AuthService } from './auth.service';
import { RealtimeService } from './realtime.service';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private http = inject(HttpClient);
  private realtime = inject(RealtimeService);
  private auth = inject(AuthService);

  readonly items = signal<AppNotification[]>([]);
  readonly unread = computed(() => this.items().filter((n) => !n.read).length);

  constructor() {
    // Nouvelle notification poussée par le serveur : elle apparaît en tête de liste, le badge se met à jour
    this.realtime.notification$.pipe(takeUntilDestroyed()).subscribe((n) =>
      this.items.update((list) => (list.some((x) => x.id === n.id) ? list : [n, ...list])),
    );
    this.realtime.reconnected$.pipe(takeUntilDestroyed()).subscribe(() => {
      if (this.auth.isClient()) this.refresh().subscribe({ error: () => undefined });
    });
  }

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
