import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { TelegramService } from '../services/telegram.service';
import { TelegramLinkCode, TelegramLinkStatus } from '../model/credit.model';
import { httpErrorMessage } from '../utils/http-error';

@Component({
  selector: 'app-telegram-link',
  imports: [DatePipe],
  templateUrl: './telegram-link.html',
})
export class TelegramLink {
  private service = inject(TelegramService);

  protected readonly status = signal<TelegramLinkStatus | null>(null);
  protected readonly code = signal<TelegramLinkCode | null>(null);
  protected readonly loading = signal(false);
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
      },
      error: (err) => {
        this.errorMessage.set(httpErrorMessage(err));
        this.loading.set(false);
      },
    });
  }

  unlink() {
    this.service.unlink().subscribe({
      next: () => {
        this.code.set(null);
        this.refresh();
      },
      error: (err) => this.errorMessage.set(httpErrorMessage(err)),
    });
  }
}
