import { Customer } from './customer.model';

export type AccountType = 'CURRENT-ACCOUNT' | 'SAVING-ACCOUNT';

export const ACCOUNT_TYPES: { value: AccountType; label: string }[] = [
  { value: 'CURRENT-ACCOUNT', label: 'Compte courant' },
  { value: 'SAVING-ACCOUNT', label: 'Compte épargne' },
];

export interface Account {
  id?: string;
  balance?: number;
  creationAt?: string;
  type?: AccountType | string;
  customerId?: number;
  customer?: Customer; // rempli uniquement par GET /accounts/{id}
}
