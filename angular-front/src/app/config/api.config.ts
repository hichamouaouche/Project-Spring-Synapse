// Toutes les requêtes passent par la Gateway (port 9999).
// Les routes sont générées depuis Eureka : /<NOM-DU-SERVICE-EN-MAJUSCULES>/...
export const GATEWAY_URL = 'http://localhost:9999';

export const API = {
  accounts: `${GATEWAY_URL}/EBANK-SERVICE/accounts`,
  customers: `${GATEWAY_URL}/CUSTOMER-SERVICE/customers`,
  chat: `${GATEWAY_URL}/EBANK-BOT/chat`,
};
