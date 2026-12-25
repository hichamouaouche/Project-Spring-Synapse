import { Component, ElementRef, ViewChild, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { TelegramService } from '../services/telegram.service';
import { httpErrorMessage } from '../utils/http-error';

interface ChatLine {
  from: 'bot' | 'me';
  text: string;
  time: Date;
}

/**
 * Le chat du bot E-Bank affiche dans l'espace client : meme conversation (et meme brouillon) que dans Telegram,
 * y compris la confirmation explicite « OUI » avant tout depot.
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

  protected readonly lines = signal<ChatLine[]>([
    {
      from: 'bot',
      text: 'Bonjour ! Je suis le bot E-Bank, le même que sur Telegram. Tapez /credit pour déposer une demande de crédit.',
      time: new Date(),
    },
  ]);
  protected readonly sending = signal(false);
  protected readonly error = signal('');
  protected draft = '';

  protected readonly shortcuts = [
    { label: '/credit', send: '/credit' },
    { label: 'OUI', send: 'OUI' },
    { label: 'NON', send: 'NON' },
    { label: '/annuler', send: '/annuler' },
  ];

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

  private push(from: 'bot' | 'me', text: string) {
    this.lines.update((l) => [...l, { from, text, time: new Date() }]);
    setTimeout(() => {
      const el = this.scroller?.nativeElement;
      if (el) el.scrollTop = el.scrollHeight;
    });
  }
}
