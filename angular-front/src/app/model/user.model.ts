/**
 * ADMIN : agent conformité (valide les dossiers) ; ANALYSTE : analyste risque (seconde validation des gros crédits) ;
 * PENDING : inscrit, sans rôle métier tant que son dossier n'est pas validé.
 */
export type Role = 'CLIENT' | 'CONSEILLER' | 'ANALYSTE' | 'ADMIN' | 'PENDING';

export interface AppUser {
  id: string; // identifiant Keycloak (claim "sub")
  username: string;
  fullName: string;
  role: Role;
}
