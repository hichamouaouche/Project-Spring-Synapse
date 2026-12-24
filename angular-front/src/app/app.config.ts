import { ApplicationConfig, inject, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { AuthService } from './services/auth.service';
import { authInterceptor } from './services/auth.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withFetch(), withInterceptors([authInterceptor])),
    // Connexion Keycloak avant l'affichage de l'application
    provideAppInitializer(() => inject(AuthService).init()),
    // withComponentInputBinding : les paramètres de route (:id, ?customerId=) arrivent dans les input()
    provideRouter(routes, withComponentInputBinding()),
  ],
};
