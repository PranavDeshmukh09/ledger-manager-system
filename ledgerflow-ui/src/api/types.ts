export type Role = 'ADMIN' | 'MANAGER' | 'MEMBER';
export type AccountType =
  | 'TREASURY'
  | 'WALLET'
  | 'DEPARTMENT_BUDGET'
  | 'REVENUE'
  | 'VENDOR_CLEARING'
  | 'EXTERNAL_FUNDING';
export type AccountStatus = 'ACTIVE' | 'FROZEN' | 'CLOSED';
export type EntryType = 'DEBIT' | 'CREDIT';
export type ExpenseStatus = 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED' | 'SETTLED';
export type ReviewDecision = 'APPROVE' | 'REJECT';
export type BillingCycle = 'MONTHLY' | 'ANNUAL';
export type SubscriptionStatus = 'ACTIVE' | 'PAST_DUE' | 'CANCELLED';

export interface ApiResponse<T> {
  success: boolean;
  data: T;
  timestamp: string;
  correlationId: string | null;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  errorCode?: string;
  correlationId?: string;
  errors?: Record<string, string>;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInMs: number;
  tenantId: string;
  userId: string;
  treasuryAccountId: string | null;
  role: Role;
}

export interface SessionInfo {
  accessToken: string;
  tenantId: string;
  userId: string;
  role: Role;
  email: string;
  tenantSlug: string;
}

export interface UserResponse {
  id: string;
  tenantId: string;
  email: string;
  fullName: string;
  role: Role;
  active: boolean;
  walletAccountId: string | null;
}

export interface AccountResponse {
  id: string;
  tenantId: string;
  ownerUserId: string | null;
  name: string;
  accountType: AccountType;
  currency: string;
  balance: number | string;
  monthlySpendCap: number | string | null;
  status: AccountStatus;
  createdAt: string;
}

export interface LedgerEntryResponse {
  id: string;
  transactionGroupId: string;
  accountId: string;
  entryType: EntryType;
  amount: number | string;
  currency: string;
  reference: string | null;
  description: string | null;
  createdAt: string;
}

export interface TransactionResponse {
  transactionGroupId: string;
  tenantId: string;
  sourceAccountId: string;
  destinationAccountId: string;
  amount: number | string;
  currency: string;
  sourceBalanceAfter: number | string;
  destinationBalanceAfter: number | string;
  reference: string | null;
  executedAt: string;
}

export interface ExpenseResponse {
  id: string;
  tenantId: string;
  submittedByUserId: string;
  sourceAccountId: string;
  clearingAccountId: string;
  amount: number | string;
  currency: string;
  category: string;
  description: string;
  status: ExpenseStatus;
  reviewedByUserId: string | null;
  rejectionReason: string | null;
  transactionGroupId: string | null;
  reviewedAt: string | null;
  createdAt: string;
}

export interface PlanResponse {
  id: string;
  tenantId: string;
  name: string;
  amount: number | string;
  currency: string;
  billingCycle: BillingCycle;
  active: boolean;
  createdAt: string;
}

export interface SubscriptionResponse {
  id: string;
  tenantId: string;
  planId: string;
  subscriberAccountId: string;
  revenueAccountId: string;
  status: SubscriptionStatus;
  nextBillingDate: string;
  lastBilledAt: string | null;
  createdAt: string;
}

export interface CurrencyBalanceSummary {
  currency: string;
  totalDebit: number | string;
  totalCredit: number | string;
  balanced: boolean;
}

export interface ReconciliationReport {
  tenantId: string;
  healthy: boolean;
  discrepancyCount: number;
  currencySummaries: CurrencyBalanceSummary[];
  checkedAt: string;
}

export interface AuditLogResponse {
  id: string;
  tenantId: string;
  actorId: string | null;
  eventType: string;
  entityType: string | null;
  entityId: string | null;
  correlationId: string | null;
  payload: string;
  createdAt: string;
}
