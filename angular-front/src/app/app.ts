import { Component, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { AuthService } from './services/auth.service';
import { NotificationService } from './services/notification.service';
import { RealtimeService } from './services/realtime.service';
import { ThemeService } from './services/theme.service';

@Component({
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly year = new Date().getFullYear();
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  protected readonly notifications = inject(NotificationService);
  protected readonly realtime = inject(RealtimeService);
  protected readonly menuOpen = signal(false);
  private router = inject(Router);

  constructor() {
    // Flux temps réel ouvert tant que l'utilisateur est connecté
    effect(() => {
      if (this.auth.isClient() || this.auth.isCreditStaff()) {
        this.realtime.start();
        if (this.auth.isClient()) this.notifications.refresh().subscribe({ error: () => undefined });
      } else {
        this.realtime.stop();
      }
    });
    // Met à jour le badge de notifications du client à chaque navigation
    this.router.events
      .pipe(filter((e) => e instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(() => {
        if (this.auth.isClient()) this.notifications.refresh().subscribe({ error: () => undefined });
      });
  }

  /** Recherche rapide : ouvre la liste des demandes filtrée (conseiller : toutes ; client : les siennes). */
  search(event: Event, term: string) {
    event.preventDefault();
    const q = term.trim();
    this.router.navigate([this.auth.isCreditStaff() ? '/advisor/credits' : '/credits'], { queryParams: { q: q || null } });
    this.closeMenu();
  }

  closeMenu() {
    this.menuOpen.set(false);
  }

  logout() {
    this.auth.logout();
  }
}
