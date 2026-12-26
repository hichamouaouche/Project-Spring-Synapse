/** PENDING : inscrit, sans rôle métier tant que l'administrateur n'a pas validé le dossier. */
export type Role = 'CLIENT' | 'CONSEILLER' | 'ADMIN' | 'PENDING';

export interface AppUser {
  id: string; // identifiant Keycloak (claim "sub")
  username: string;
  fullName: string;
  role: Role;
}
