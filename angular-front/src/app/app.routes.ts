import { Routes } from '@angular/router';
import { Home } from './home/home';
import { Accounts } from './accounts/accounts';
import { AccountDetails } from './account-details/account-details';
import { NewAccount } from './new-account/new-account';
import { Customers } from './customers/customers';
import { NewCustomer } from './new-customer/new-customer';
import { Chat } from './chat/chat';
import { Login } from './login/login';
import { adminGuard, authGuard, guestGuard } from './guards/auth.guard';

export const routes: Routes = [
  { path: 'login', component: Login, canActivate: [guestGuard], title: 'E-Bank | Connexion' },
  {
    // Toutes les pages de l'application nécessitent d'être connecté
    path: '',
    canActivateChild: [authGuard],
    children: [
      { path: '', component: Home, title: 'E-Bank | Accueil' },
      { path: 'accounts', component: Accounts, title: 'E-Bank | Comptes' },
      { path: 'accounts/new', component: NewAccount, canActivate: [adminGuard], title: 'E-Bank | Nouveau compte' },
      { path: 'accounts/:id', component: AccountDetails, title: 'E-Bank | Détail du compte' },
      { path: 'customers', component: Customers, title: 'E-Bank | Clients' },
      { path: 'customers/new', component: NewCustomer, canActivate: [adminGuard], title: 'E-Bank | Nouveau client' },
      { path: 'chat', component: Chat, title: 'E-Bank | Assistant IA' },
    ],
  },
  { path: '**', redirectTo: '' },
];
