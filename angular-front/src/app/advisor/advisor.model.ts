import {CreditStatus} from '../credits/credit.model';

export interface AdvisorCredit {
  reference: string;
  customerId: string;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  channel: 'ANGULAR' | 'TELEGRAM';
  createdAt: string;
  decidedAt?: string | null;
  decisionReason?: string | null;
  decidedBy?: string | null;
}

export interface DashboardStats {
  from: string | null;
  to: string | null;
  total: number;
  pending: number;
  accepted: number;
  refused: number;
  averageDecisionDelayHours: number | null;
}
