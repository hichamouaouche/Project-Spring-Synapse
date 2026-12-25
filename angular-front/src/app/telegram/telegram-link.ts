import { Component, OnDestroy, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { TelegramService } from '../services/telegram.service';
import { TelegramLinkCode, TelegramLinkStatus } from '../model/credit.model';
import { httpErrorMessage } from '../utils/http-error';
import { TelegramChat } from './telegram-chat';
import * as QRCode from 'qrcode';

@Component({
  selector: 'app-telegram-link',
  imports: [DatePipe, TelegramChat],
  templateUrl: './telegram-link.html',
  styleUrl: './telegram-link.css',
})
export class TelegramLink implements OnDestroy {
  private service = inject(TelegramService);

  protected readonly status = signal<TelegramLinkStatus | null>(null);
  protected readonly code = signal<TelegramLinkCode | null>(null);
  protected readonly qr = signal<string | null>(null);
  private poll?: ReturnType<typeof setInterval>;
  protected readonly loading = signal(false);
  protected readonly confirmUnlink = signal(false);
  protected readonly errorMessage = signal('');

  constructor() {
    this.refresh();
  }

  refresh() {
    this.service.status().subscribe({
      next: (s) => this.status.set(s),
      error: (err) => this.errorMessage.set(httpErrorMessage(err)),
    });
  }

  generate() {
    this.loading.set(true);
    this.errorMessage.set('');
    this.service.createCode().subscribe({
      next: (c) => {
        this.code.set(c);
        this.loading.set(false);
        this.showQr(c);
        this.watchLink();
      },
      error: (err) => {
        this.errorMessage.set(httpErrorMessage(err));
        this.loading.set(false);
      },
    });
  }

  /** QR code du lien profond : le telephone l'ouvre directement dans Telegram (sans rien saisir). */
  private showQr(c: TelegramLinkCode) {
    this.qr.set(null);
    if (!c.deepLink) return;
    QRCode.toDataURL(c.deepLink, { width: 220, margin: 1 }).then((url) => this.qr.set(url));
  }

  /** Une fois le code genere, on surveille l'association pour afficher "Associe" des que le client a scanne le QR. */
  private watchLink() {
    this.stopWatching();
    let tries = 0;
    this.poll = setInterval(() => {
      tries++;
      this.service.status().subscribe({
        next: (s) => {
          this.status.set(s);
          if (s.linked || tries > 200) {
            this.stopWatching();
            if (s.linked) {
              this.code.set(null);
              this.qr.set(null);
            }
          }
        },
        error: () => this.stopWatching(),
      });
    }, 3000);
  }

  private stopWatching() {
    if (this.poll) clearInterval(this.poll);
    this.poll = undefined;
  }

  ngOnDestroy() {
    this.stopWatching();
  }

  unlink() {
    this.service.unlink().subscribe({
      next: () => {
        this.code.set(null);
        this.qr.set(null);
        this.confirmUnlink.set(false);
        this.refresh();
      },
      error: (err) => this.errorMessage.set(httpErrorMessage(err)),
    });
  }
}
