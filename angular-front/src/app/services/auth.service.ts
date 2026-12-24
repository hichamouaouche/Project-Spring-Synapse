import { Injectable, computed, signal } from '@angular/core';
import Keycloak from 'keycloak-js';
import { KEYCLOAK } from '../config/api.config';
import { AppUser } from '../model/user.model';

/**
 * Authentification via Keycloak (OpenID Connect, Authorization Code + PKCE).
 * Le mot de passe n'est jamais saisi dans l'application : la page de connexion est celle de Keycloak.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly keycloak = new Keycloak({ url: KEYCLOAK.url, realm: KEYCLOAK.realm, clientId: KEYCLOAK.clientId });

  readonly user = signal<AppUser | null>(null);
  readonly isAuthenticated = computed(() => this.user() !== null);
  readonly isAdvisor = computed(() => this.user()?.role === 'CONSEILLER');
  readonly isClient = computed(() => this.user()?.role === 'CLIENT');

  /** Appelé au démarrage de l'application : redirige vers Keycloak si l'utilisateur n'est pas connecté. */
  async init(): Promise<void> {
    const authenticated = await this.keycloak.init({
      onLoad: 'login-required',
      pkceMethod: 'S256',
      checkLoginIframe: false,
    });
    if (authenticated) this.user.set(this.readUser());
  }

  /** Jeton d'accès valide (rafraîchi s'il expire dans moins de 30 s). */
  async getToken(): Promise<string | undefined> {
    try {
      await this.keycloak.updateToken(30);
    } catch {
      await this.keycloak.login(); // session expirée : nouvelle connexion
    }
    return this.keycloak.token;
  }

  logout() {
    this.user.set(null);
    void this.keycloak.logout({ redirectUri: window.location.origin });
  }

  private readUser(): AppUser {
    const t = (this.keycloak.tokenParsed ?? {}) as Record<string, any>;
    const roles: string[] = t['realm_access']?.roles ?? [];
    return {
      id: t['sub'],
      username: t['preferred_username'],
      fullName: t['name'] || t['preferred_username'],
      role: roles.includes('CONSEILLER') ? 'CONSEILLER' : 'CLIENT',
    };
  }
}
