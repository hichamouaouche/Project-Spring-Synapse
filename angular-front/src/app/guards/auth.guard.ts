import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/auth.service';

// L'utilisateur est déjà authentifié par Keycloak au démarrage ; ces gardes ne portent que sur le rôle.
// (Confort d'affichage uniquement : les vrais droits sont appliqués côté serveur.)

// Pages réservées aux conseillers (clients, comptes, traitement des demandes, tableau de bord)
export const advisorGuard: CanActivateFn = () =>
  inject(AuthService).isAdvisor() ? true : inject(Router).createUrlTree(['/']);

// La liste des demandes est partagée entre conseiller et analyste risque
export const creditStaffGuard: CanActivateFn = () =>
  inject(AuthService).isCreditStaff() ? true : inject(Router).createUrlTree(['/']);

export const adminGuard: CanActivateFn = () =>
  inject(AuthService).isAdmin() ? true : inject(Router).createUrlTree(['/']);

export const pendingGuard: CanActivateFn = () =>
  inject(AuthService).isPending() ? true : inject(Router).createUrlTree(['/']);

// L'accueil n'a de sens que pour un client ou un conseiller
export const homeGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (auth.isPending()) return router.createUrlTree(['/ouverture-de-compte']);
  if (auth.isAdmin()) return router.createUrlTree(['/admin/dossiers']);
  if (auth.isAnalyst()) return router.createUrlTree(['/advisor/credits']);
  return true;
};

// Pages réservées aux clients (dépôt de demande, notifications)
export const clientGuard: CanActivateFn = () =>
  inject(AuthService).isClient() ? true : inject(Router).createUrlTree(['/']);
