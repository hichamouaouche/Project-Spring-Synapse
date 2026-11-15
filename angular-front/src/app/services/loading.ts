import {Injectable, Service, signal} from '@angular/core';

@Injectable({
  providedIn: 'root',
})
@Service()
export class Loading {
  loading = signal<boolean>(false);


}
