import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { CreditService } from '../services/credit.service';
import { CreditStats } from '../model/credit.model';
import { DataState, RequestStatus } from '../model/state.model';
import { httpErrorMessage } from '../utils/http-error';
import { formatDuration } from '../utils/credit-format';

@Component({
  selector: 'app-dashboard',
  imports: [FormsModule],
  templateUrl: './dashboard.html',
})
export class Dashboard {
  protected readonly RequestStatus = RequestStatus;
  protected readonly format = formatDuration;
  private creditService = inject(CreditService);

  protected readonly state = signal<DataState<CreditStats>>({ status: RequestStatus.LOADING });
  protected from = '';
  protected to = '';

  constructor() {
    this.load();
  }

  load() {
    this.state.set({ status: RequestStatus.LOADING });
    this.creditService.stats({ from: this.from, to: this.to }).subscribe({
      next: (s) => this.state.set({ status: RequestStatus.SUCCESS, data: s }),
      error: (err) => this.state.set({ status: RequestStatus.ERROR, errorMessage: httpErrorMessage(err) }),
    });
  }

  reset() {
    this.from = '';
    this.to = '';
    this.load();
  }
}
