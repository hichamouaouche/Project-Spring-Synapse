import { HttpErrorResponse } from '@angular/common/http';

// Transforme une erreur HTTP en message lisible pour l'utilisateur
export function httpErrorMessage(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) {
      return 'Serveur injoignable : vérifiez que la gateway (port 9999) et les microservices sont démarrés.';
    }
    if (err.status === 404) {
      return 'Ressource introuvable (404). Le service est-il bien enregistré dans Eureka ?';
    }
    if (err.status === 503) {
      return "Service indisponible (503) : il n'est pas (encore) enregistré dans Eureka.";
    }
    if (typeof err.error === 'string' && err.error.trim() && !err.error.trim().startsWith('{')) {
      return err.error; // message texte renvoyé par le backend (ex: ebank-bot)
    }
    const backendMessage =
      err.error && typeof err.error === 'object' && 'message' in err.error ? err.error.message : '';
    return `Erreur ${err.status} ${err.statusText}${backendMessage ? ' : ' + backendMessage : ''}`;
  }
  return 'Erreur inattendue.';
}
