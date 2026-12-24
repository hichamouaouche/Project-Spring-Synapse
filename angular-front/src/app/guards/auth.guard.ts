import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

// L'utilisateur est déjà authentifié par Keycloak au démarrage ; ces gardes ne portent que sur le rôle.
// (Confort d'affichage uniquement : les vrais droits sont appliqués côté serveur.)

// Pages réservées aux conseillers (clients, comptes, traitement des demandes, tableau de bord)
export const advisorGuard: CanActivateFn = () =>
  inject(AuthService).isAdvisor() ? true : inject(Router).createUrlTree(['/']);

// Pages réservées aux clients (dépôt de demande, notifications)
export const clientGuard: CanActivateFn = () =>
  inject(AuthService).isClient() ? true : inject(Router).createUrlTree(['/']);
