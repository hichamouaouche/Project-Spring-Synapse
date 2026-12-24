export type Role = 'CLIENT' | 'CONSEILLER';

export interface AppUser {
  id: string; // identifiant Keycloak (claim "sub")
  username: string;
  fullName: string;
  role: Role;
}
