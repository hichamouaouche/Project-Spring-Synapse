import { Injectable, inject, signal } from '@angular/core';
import { Subject } from 'rxjs';
import { API } from '../config/api.config';
import { AppNotification, CreditRequest, STATUS_LABEL } from '../model/credit.model';
import { AuthService } from './auth.service';

export interface Toast {
  id: number;
  icon: string;
  tone: 'info' | 'success' | 'danger';
  title: string;
  text: string;
  link?: string;
}

type SseHandler = (event: string, data: string) => void;

/**
 * Abonnement temps réel (Server-Sent Events) aux flux du backend :
 *  - credit-service : demandes créées / décidées (tout pour un conseiller, les siennes pour un client) ;
 *  - notification-service : nouvelles notifications du client.
 * EventSource ne sait pas envoyer l'en-tête Authorization : le flux est lu avec fetch (jeton Keycloak).
 * Si la connexion tombe, elle est rétablie automatiquement et les écrans rechargent leurs données.
 */
@Injectable({ providedIn: 'root' })
export class RealtimeService {
  private auth = inject(AuthService);
  private controller: AbortController | null = null;
  private toastSeq = 0;

  /** Émet à chaque changement d'une demande (ou après une reconnexion) : les écrans se rechargent. */
  readonly creditChanged$ = new Subject<void>();
  /** Nouvelle notification reçue pour le client connecté. */
  readonly notification$ = new Subject<AppNotification>();
  /** Émet quand un flux est rétabli : des événements ont pu être manqués, il faut recharger. */
  readonly reconnected$ = new Subject<void>();
  readonly toasts = signal<Toast[]>([]);
  private wanted = false;
  private opened = false;

  constructor() {
    // Un navigateur limite le nombre de connexions par serveur : un onglet masqué ferme ses flux,
    // puis les rouvre (et recharge ses données) quand il redevient visible.
    document.addEventListener('visibilitychange', () => {
      if (!this.wanted) return;
      if (document.hidden) this.disconnect();
      else this.connect();
    });
  }

  start() {
    this.wanted = true;
    if (!document.hidden) this.connect();
  }

  private connect() {
    if (this.controller) return;
    this.controller = new AbortController();
    const signal = this.controller.signal;
    void this.listen(`${API.credits}/stream`, signal, (event, data) => this.onCredit(event, data));
    if (this.auth.isClient()) {
      void this.listen(`${API.notifications}/stream`, signal, (event, data) => {
        if (event === 'notification') this.notification$.next(JSON.parse(data) as AppNotification);
      });
    }
    // réouverture après un onglet masqué : rattraper ce qui s'est passé entre-temps
    if (this.opened) this.catchUp();
    this.opened = true;
  }

  private catchUp() {
    this.creditChanged$.next();
    this.reconnected$.next();
  }

  private disconnect() {
    this.controller?.abort();
    this.controller = null;
  }

  stop() {
    this.wanted = false;
    this.opened = false;
    this.disconnect();
    this.toasts.set([]);
  }

  dismiss(id: number) {
    this.toasts.update((list) => list.filter((t) => t.id !== id));
  }

  private onCredit(event: string, data: string) {
    if (event !== 'credit-created' && event !== 'credit-advised' && event !== 'credit-decided') return;
    const r = JSON.parse(data) as CreditRequest;
    this.creditChanged$.next();
    const me = this.auth.user();
    const amount = new Intl.NumberFormat('fr-FR').format(r.amount) + ' MAD';
    if (this.auth.isAnalyst()) {
      if (event === 'credit-advised') {
        this.toast({ icon: 'bi-shield-exclamation', tone: 'info', title: 'Gros crédit à valider',
          text: `${r.customerName} · ${amount} · ${r.reference}`, link: '/advisor/credits' });
      }
    } else if (this.auth.isAdvisor()) {
      if (event === 'credit-created') {
        const via = r.channel === 'TELEGRAM' ? ' via Telegram' : '';
        this.toast({ icon: 'bi-inbox', tone: 'info', title: 'Nouvelle demande de crédit',
          text: `${r.customerName} · ${amount}${via} · ${r.reference}`, link: '/advisor/credits' });
      } else if (event === 'credit-decided' && r.decidedBy && r.decidedBy !== me?.fullName) {
        this.toast({ icon: 'bi-check2-circle', tone: 'info', title: 'Demande traitée',
          text: `${r.reference} : ${STATUS_LABEL[r.status].toLowerCase()} par ${r.decidedBy}` });
      }
    } else if (event === 'credit-created' && r.channel === 'TELEGRAM') {
      this.toast({ icon: 'bi-telegram', tone: 'info', title: 'Demande déposée via Telegram',
        text: `${r.reference} · ${amount} : elle est en attente d'examen.`, link: '/credits' });
    } else if (event === 'credit-decided') {
      const ok = r.status === 'ACCEPTED';
      this.toast({ icon: ok ? 'bi-check-circle' : 'bi-x-circle', tone: ok ? 'success' : 'danger',
        title: ok ? 'Demande acceptée' : 'Demande refusée',
        text: `${r.reference} · ${amount}` + (ok || !r.decisionReason ? '' : ` · Motif : ${r.decisionReason}`), link: '/notifications' });
    }
  }

  private toast(t: Omit<Toast, 'id'>) {
    const id = ++this.toastSeq;
    this.toasts.update((list) => [...list.slice(-3), { id, ...t }]);
    setTimeout(() => this.dismiss(id), 7000);
  }

  /** Lit un flux SSE en boucle : reconnexion avec attente croissante (1 s, 2 s … 30 s). */
  private async listen(url: string, signal: AbortSignal, handler: SseHandler) {
    let attempt = 0;
    let connectedBefore = false;
    while (!signal.aborted) {
      try {
        const token = await this.auth.getToken();
        const res = await fetch(url, {
          headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
          signal,
        });
        if (!res.ok || !res.body) throw new Error(`HTTP ${res.status}`);
        attempt = 0;
        // après une coupure, des événements ont pu être manqués : on demande un rechargement
        if (connectedBefore) this.catchUp();
        connectedBefore = true;
        const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
        let buffer = '';
        for (;;) {
          const { value, done } = await reader.read();
          if (done) break;
          buffer = (buffer + value).replace(/\r\n/g, '\n');
          let end: number;
          while ((end = buffer.indexOf('\n\n')) >= 0) {
            const block = buffer.slice(0, end);
            buffer = buffer.slice(end + 2);
            this.dispatch(block, handler);
          }
        }
      } catch {
        if (signal.aborted) return;
      }
      await new Promise((resolve) => setTimeout(resolve, Math.min(30_000, 1000 * 2 ** attempt++)));
    }
  }

  private dispatch(block: string, handler: SseHandler) {
    let event = 'message';
    const data: string[] = [];
    for (const line of block.split('\n')) {
      if (line.startsWith(':')) continue; // commentaire / battement de coeur
      if (line.startsWith('event:')) event = line.slice(6).trim();
      else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''));
    }
    if (data.length) {
      try {
        handler(event, data.join('\n'));
      } catch {
        /* événement illisible : ignoré */
      }
    }
  }
}
