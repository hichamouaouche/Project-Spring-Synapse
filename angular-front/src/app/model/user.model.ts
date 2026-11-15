export type Role = 'ADMIN' | 'USER';

export interface AppUser {
  username: string;
  fullName: string;
  role: Role;
}
