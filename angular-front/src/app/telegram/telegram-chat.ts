import { Component, ElementRef, ViewChild, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TelegramService } from '../services/telegram.service';
import { httpErrorMessage } from '../utils/http-error';

interface ChatLine {
  from: 'bot' | 'me';
  text: string;
  time: string; // ISO
}

const STORAGE_KEY = 'ebank.webchat';
const WELCOME: ChatLine = {
  from: 'bot',
  text: 'Bonjour, je suis le bot E-Bank. Tapez /credit pour déposer une demande de crédit : je vous demanderai le montant et la durée, puis votre confirmation.',
  time: new Date().toISOString(),
};

/**
 * Le chat du bot E-Bank dans l'espace client : même conversation (et même brouillon) que dans Telegram,
 * y compris la confirmation explicite « OUI » avant tout dépôt.
 */
@Component({
  selector: 'app-telegram-chat',
  imports: [FormsModule],
  templateUrl: './telegram-chat.html',
  styleUrl: './telegram-chat.css',
})
export class TelegramChat {
  private service = inject(TelegramService);

  @ViewChild('scroller') private scroller?: ElementRef<HTMLElement>;

  protected readonly lines = signal<ChatLine[]>(this.restore());
  protected readonly sending = signal(false);
  protected readonly error = signal('');
  protected draft = '';

  /** Réponses rapides adaptées à l'étape de la conversation (le bot reste seul juge de ce qu'il accepte). */
  protected readonly suggestions = computed<{ label: string; send: string; primary?: boolean }[]>(() => {
    const last = [...this.lines()].reverse().find((l) => l.from === 'bot')?.text.toLowerCase() ?? '';
    if (last.includes('repondez oui')) {
      return [
        { label: 'Oui, confirmer', send: 'OUI', primary: true },
        { label: 'Non, annuler', send: 'NON' },
      ];
    }
    if (last.includes('quel montant') || last.includes('montant invalide')) {
      return ['10 000', '50 000', '100 000', '250 000'].map((v) => ({ label: `${v} MAD`, send: v.replace(' ', '') }))
        .concat([{ label: 'Annuler', send: '/annuler' }]);
    }
    if (last.includes('quelle duree') || last.includes('duree invalide')) {
      return [
        { label: '12 mois', send: '12' }, { label: '24 mois', send: '24' }, { label: '36 mois', send: '36' },
        { label: '60 mois', send: '60' }, { label: 'Annuler', send: '/annuler' },
      ];
    }
    return [{ label: 'Déposer une demande', send: '/credit', primary: true }, { label: 'Aide', send: '/aide' }];
  });

  constructor() {
    setTimeout(() => this.scrollDown());
  }

  send(text: string = this.draft) {
    const value = text.trim();
    if (!value || this.sending()) return;
    this.draft = '';
    this.error.set('');
    this.push('me', value);
    this.sending.set(true);
    this.service.sendChat(value).subscribe({
      next: (r) => {
        this.push('bot', r.reply);
        this.sending.set(false);
      },
      error: (err) => {
        this.error.set(httpErrorMessage(err));
        this.sending.set(false);
      },
    });
  }

  clear() {
    this.lines.set([{ ...WELCOME, time: new Date().toISOString() }]);
    this.persist();
  }

  protected hhmm(iso: string): string {
    const d = new Date(iso);
    return `${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}`;
  }

  private push(from: 'bot' | 'me', text: string) {
    this.lines.update((l) => [...l, { from, text, time: new Date().toISOString() }]);
    this.persist();
    setTimeout(() => this.scrollDown());
  }

  private scrollDown() {
    const el = this.scroller?.nativeElement;
    if (el) el.scrollTop = el.scrollHeight;
  }

  // L'historique d'affichage reste dans l'onglet (sessionStorage) ; l'état de la demande, lui, vit côté serveur.
  private persist() {
    try {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(this.lines().slice(-60)));
    } catch { /* affichage seulement */ }
  }

  private restore(): ChatLine[] {
    try {
      const saved = JSON.parse(sessionStorage.getItem(STORAGE_KEY) ?? 'null');
      if (Array.isArray(saved) && saved.length) return saved;
    } catch { /* historique illisible : on repart du message d'accueil */ }
    return [WELCOME];
  }
}
