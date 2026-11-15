import { AppUser } from '../model/user.model';

// Le backend n'a pas (encore) de service d'authentification :
// les comptes de démonstration sont définis côté front.
// À remplacer par Keycloak / OAuth2 (voir "Perspectives" du README).
export const DEMO_USERS: (AppUser & { password: string })[] = [
  { username: 'admin', password: 'admin123', fullName: 'Administrateur', role: 'ADMIN' },
  { username: 'user', password: 'user123', fullName: 'Conseiller', role: 'USER' },
];
