import {Injectable, signal} from '@angular/core';

@Injectable({ providedIn: 'root' })
export class Loading {
  loading = signal<boolean>(false);
}
