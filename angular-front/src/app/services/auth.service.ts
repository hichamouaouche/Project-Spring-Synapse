import { Injectable, computed, signal } from '@angular/core';
import { AppUser } from '../model/user.model';
import { DEMO_USERS } from '../config/users.config';

const STORAGE_KEY = 'ebank.session';

@Injectable({ providedIn: 'root' })
export class AuthService {
  // Utilisateur connecté (null = déconnecté), restauré au rechargement de la page
  readonly user = signal<AppUser | null>(this.restore());
  readonly isAuthenticated = computed(() => this.user() !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');

  login(username: string, password: string): boolean {
    const found = DEMO_USERS.find((u) => u.username === username.trim() && u.password === password);
    if (!found) return false;
    const user: AppUser = { username: found.username, fullName: found.fullName, role: found.role };
    this.user.set(user);
    try {
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(user));
    } catch {
      /* stockage indisponible (navigation privée) : la session reste en mémoire */
    }
    return true;
  }

  logout() {
    this.user.set(null);
    try {
      sessionStorage.removeItem(STORAGE_KEY);
    } catch {
      /* rien à faire */
    }
  }

  private restore(): AppUser | null {
    try {
      const raw = sessionStorage.getItem(STORAGE_KEY);
      return raw ? (JSON.parse(raw) as AppUser) : null;
    } catch {
      return null;
    }
  }
}
