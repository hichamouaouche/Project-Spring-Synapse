import { Routes } from '@angular/router';
import { Home } from './home/home';
import { Accounts } from './accounts/accounts';
import { AccountDetails } from './account-details/account-details';
import { NewAccount } from './new-account/new-account';
import { Customers } from './customers/customers';
import { NewCustomer } from './new-customer/new-customer';
import { Chat } from './chat/chat';
import { MyCredits } from './credits/my-credits';
import { Notifications } from './notifications/notifications';
import { TelegramLink } from './telegram/telegram-link';
import { AdvisorCredits } from './advisor/advisor-credits';
import { Dashboard } from './advisor/dashboard';
import { adminGuard, advisorGuard, clientGuard, creditStaffGuard, homeGuard, pendingGuard } from './guards/auth.guard';
import { AccountOpening } from './onboarding/account-opening';
import { Applications } from './onboarding/applications';

// L'authentification est assurée par Keycloak avant même le chargement du routeur.
export const routes: Routes = [
  { path: '', component: Home, canActivate: [homeGuard], title: 'E-Bank | Accueil' },
  { path: 'ouverture-de-compte', component: AccountOpening, canActivate: [pendingGuard], title: 'E-Bank | Ouverture de compte' },
  { path: 'admin/dossiers', component: Applications, canActivate: [adminGuard], title: 'E-Bank | Dossiers à valider' },
  // Espace client
  { path: 'credits', component: MyCredits, canActivate: [clientGuard], title: 'E-Bank | Mes demandes de crédit' },
  { path: 'notifications', component: Notifications, canActivate: [clientGuard], title: 'E-Bank | Notifications' },
  { path: 'telegram', component: TelegramLink, canActivate: [clientGuard], title: 'E-Bank | Mon Telegram' },
  // Espace conseiller
  { path: 'advisor/credits', component: AdvisorCredits, canActivate: [creditStaffGuard], title: 'E-Bank | Demandes de crédit' },
  { path: 'advisor/dashboard', component: Dashboard, canActivate: [advisorGuard], title: 'E-Bank | Tableau de bord' },
  { path: 'accounts', component: Accounts, canActivate: [advisorGuard], title: 'E-Bank | Comptes' },
  { path: 'accounts/new', component: NewAccount, canActivate: [advisorGuard], title: 'E-Bank | Nouveau compte' },
  { path: 'accounts/:id', component: AccountDetails, canActivate: [advisorGuard], title: 'E-Bank | Détail du compte' },
  { path: 'customers', component: Customers, canActivate: [advisorGuard], title: 'E-Bank | Clients' },
  { path: 'customers/new', component: NewCustomer, canActivate: [advisorGuard], title: 'E-Bank | Nouveau client' },
  { path: 'chat', component: Chat, canActivate: [advisorGuard], title: 'E-Bank | Assistant IA' },
  { path: '**', redirectTo: '' },
];
