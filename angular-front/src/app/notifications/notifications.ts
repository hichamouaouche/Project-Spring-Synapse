import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { NotificationService } from '../services/notification.service';
import { httpErrorMessage } from '../utils/http-error';
import { statusBadge } from '../utils/credit-format';
import { STATUS_LABEL } from '../model/credit.model';

@Component({
  selector: 'app-notifications',
  imports: [DatePipe],
  templateUrl: './notifications.html',
})
export class Notifications {
  protected readonly service = inject(NotificationService);
  protected readonly statusLabel = STATUS_LABEL;
  protected readonly badge = statusBadge;
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal('');

  constructor() {
    this.load();
  }

  load() {
    this.loading.set(true);
    this.service.refresh().subscribe({
      next: () => this.loading.set(false),
      error: (err) => {
        this.loading.set(false);
        this.errorMessage.set(httpErrorMessage(err));
      },
    });
  }

  markRead(id: string) {
    this.service.markRead(id).subscribe();
  }
}
