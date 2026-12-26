// Toutes les requêtes passent par la Gateway (port 9999).
// Les routes sont générées depuis Eureka : /<NOM-DU-SERVICE-EN-MAJUSCULES>/...
const runtime = (globalThis as { __EBANK_CONFIG__?: { gatewayUrl?: string; keycloakUrl?: string } }).__EBANK_CONFIG__;
export const GATEWAY_URL = runtime?.gatewayUrl ?? 'http://localhost:9999';

export const API = {
  accounts: `${GATEWAY_URL}/EBANK-SERVICE/accounts`,
  customers: `${GATEWAY_URL}/CUSTOMER-SERVICE/customers`,
  chat: `${GATEWAY_URL}/EBANK-BOT/chat`,
  credits: `${GATEWAY_URL}/CREDIT-SERVICE/credits`,
  notifications: `${GATEWAY_URL}/NOTIFICATION-SERVICE/notifications`,
  audit: `${GATEWAY_URL}/AUDIT-SERVICE/audit`,
  telegram: `${GATEWAY_URL}/CREDIT-SERVICE/telegram`,
  onboarding: `${GATEWAY_URL}/CUSTOMER-SERVICE/onboarding`,
  webChat: `${GATEWAY_URL}/EBANK-BOT/web-chat/message`,
};

// Serveur d'identité Keycloak (OpenID Connect, flux Authorization Code + PKCE)
export const KEYCLOAK = {
  url: runtime?.keycloakUrl ?? 'http://localhost:8180',
  realm: 'ebank',
  clientId: 'ebank-angular',
};
