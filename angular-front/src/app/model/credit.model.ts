export type CreditStatus = 'PENDING' | 'ACCEPTED' | 'REFUSED';
export type Channel = 'ANGULAR' | 'TELEGRAM';

export interface CreditRequest {
  reference: string;
  customerId: string;
  customerName: string;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  channel: Channel;
  decisionReason?: string;
  decidedBy?: string;
  submittedAt: string;
  decidedAt?: string;
  /** Gros crédit : accord du conseiller en attente de l'analyste risque (jamais envoyé au client). */
  firstApprovedBy?: string;
  firstApprovedAt?: string;
  firstApprovalComment?: string;
}

export interface CreditStats {
  total: number;
  pending: number;
  accepted: number;
  refused: number;
  averageDecisionSeconds: number | null;
}

export interface AppNotification {
  id: string;
  reference: string;
  status: CreditStatus;
  message: string;
  read: boolean;
  createdAt: string;
}

export interface AuditEntry {
  id: string;
  reference: string;
  type: 'CREDIT_CREATED' | 'CREDIT_ADVISED' | 'CREDIT_DECIDED';
  status: CreditStatus;
  channel: Channel;
  amount: number;
  durationMonths: number;
  decisionReason?: string;
  decidedBy?: string;
  occurredAt: string;
}

export const STATUS_LABEL: Record<CreditStatus, string> = {
  PENDING: 'En attente',
  ACCEPTED: 'Acceptée',
  REFUSED: 'Refusée',
};

export interface TelegramLinkCode {
  code: string;
  expiresAt: string;
  deepLink?: string;
}

export interface TelegramLinkStatus {
  linked: boolean;
  linkedAt?: string;
  telegramId?: number;
}
