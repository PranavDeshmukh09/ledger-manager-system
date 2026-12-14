import type {
  AccountResponse,
  AccountType,
  ApiResponse,
  AuditLogResponse,
  AuthResponse,
  BillingCycle,
  ExpenseResponse,
  LedgerEntryResponse,
  PageResponse,
  PlanResponse,
  ProblemDetail,
  ReconciliationReport,
  ReviewDecision,
  Role,
  SubscriptionResponse,
  TransactionResponse,
  UserResponse,
} from './types';

export class ApiClientError extends Error {
  readonly status: number;
  readonly errorCode?: string;
  readonly correlationId?: string;
  readonly fieldErrors?: Record<string, string>;

  constructor(
    status: number,
    message: string,
    errorCode?: string,
    correlationId?: string,
    fieldErrors?: Record<string, string>
  ) {
    super(message);
    this.status = status;
    this.errorCode = errorCode;
    this.correlationId = correlationId;
    this.fieldErrors = fieldErrors;
  }
}

type RequestOptions = {
  method?: 'GET' | 'POST';
  token?: string;
  idempotencyKey?: string;
  body?: unknown;
  onUnauthorized?: () => void;
};

async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers: Record<string, string> = {
    'X-Correlation-ID': crypto.randomUUID(),
  };
  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  if (options.token) {
    headers['Authorization'] = `Bearer ${options.token}`;
  }
  if (options.idempotencyKey) {
    headers['Idempotency-Key'] = options.idempotencyKey;
  }

  let response: Response;
  try {
    response = await fetch(path, {
      method: options.method ?? 'GET',
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });
  } catch {
    throw new ApiClientError(
      0,
      'Unable to reach the Ledger Manager System API server on port 8080. Verify the backend is running.'
    );
  }

  const text = await response.text();
  const parsed = text ? safeJsonParse(text) : null;

  if (!response.ok) {
    if (response.status === 401 && options.onUnauthorized) {
      options.onUnauthorized();
    }
    const problem = (parsed ?? {}) as ProblemDetail;
    const fieldMessage = problem.errors
      ? Object.entries(problem.errors)
          .map(([field, msg]) => `${field}: ${msg}`)
          .join('; ')
      : undefined;
    throw new ApiClientError(
      response.status,
      fieldMessage || problem.detail || problem.title || `Request failed with HTTP ${response.status}`,
      problem.errorCode,
      problem.correlationId,
      problem.errors
    );
  }

  const envelope = parsed as ApiResponse<T>;
  return envelope.data;
}

function safeJsonParse(raw: string): unknown {
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

export const ledgerApi = {
  registerTenant(payload: {
    tenantName: string;
    slug: string;
    currency: string;
    adminFullName: string;
    adminEmail: string;
    password: string;
    autoApprovalLimit?: number;
  }): Promise<AuthResponse> {
    return request<AuthResponse>('/api/v1/auth/register-tenant', {
      method: 'POST',
      body: payload,
    });
  },

  login(payload: { tenantSlug: string; email: string; password: string }): Promise<AuthResponse> {
    return request<AuthResponse>('/api/v1/auth/login', {
      method: 'POST',
      body: payload,
    });
  },

  listAccounts(token: string, onUnauthorized?: () => void): Promise<AccountResponse[]> {
    return request<AccountResponse[]>('/api/v1/accounts', { token, onUnauthorized });
  },

  createAccount(
    token: string,
    payload: {
      name: string;
      accountType: AccountType;
      currency: string;
      ownerUserId?: string;
      monthlySpendCap?: number;
    },
    onUnauthorized?: () => void
  ): Promise<AccountResponse> {
    return request<AccountResponse>('/api/v1/accounts', {
      method: 'POST',
      token,
      body: payload,
      onUnauthorized,
    });
  },

  getAccountEntries(
    token: string,
    accountId: string,
    page = 0,
    size = 15,
    onUnauthorized?: () => void
  ): Promise<PageResponse<LedgerEntryResponse>> {
    return request<PageResponse<LedgerEntryResponse>>(
      `/api/v1/accounts/${accountId}/entries?page=${page}&size=${size}`,
      { token, onUnauthorized }
    );
  },

  deposit(
    token: string,
    idempotencyKey: string,
    payload: {
      destinationAccountId: string;
      amount: number;
      currency: string;
      reference?: string;
      description?: string;
    },
    onUnauthorized?: () => void
  ): Promise<TransactionResponse> {
    return request<TransactionResponse>('/api/v1/transactions/deposit', {
      method: 'POST',
      token,
      idempotencyKey,
      body: payload,
      onUnauthorized,
    });
  },

  transfer(
    token: string,
    idempotencyKey: string,
    payload: {
      sourceAccountId: string;
      destinationAccountId: string;
      amount: number;
      currency: string;
      reference?: string;
      description?: string;
    },
    onUnauthorized?: () => void
  ): Promise<TransactionResponse> {
    return request<TransactionResponse>('/api/v1/transactions/transfer', {
      method: 'POST',
      token,
      idempotencyKey,
      body: payload,
      onUnauthorized,
    });
  },

  listExpenses(
    token: string,
    page = 0,
    size = 20,
    onUnauthorized?: () => void
  ): Promise<PageResponse<ExpenseResponse>> {
    return request<PageResponse<ExpenseResponse>>(
      `/api/v1/expenses?page=${page}&size=${size}`,
      { token, onUnauthorized }
    );
  },

  submitExpense(
    token: string,
    payload: {
      sourceAccountId: string;
      clearingAccountId: string;
      amount: number;
      currency: string;
      category: string;
      description: string;
    },
    onUnauthorized?: () => void
  ): Promise<ExpenseResponse> {
    return request<ExpenseResponse>('/api/v1/expenses', {
      method: 'POST',
      token,
      body: payload,
      onUnauthorized,
    });
  },

  reviewExpense(
    token: string,
    expenseId: string,
    payload: { decision: ReviewDecision; reason?: string },
    onUnauthorized?: () => void
  ): Promise<ExpenseResponse> {
    return request<ExpenseResponse>(`/api/v1/expenses/${expenseId}/review`, {
      method: 'POST',
      token,
      body: payload,
      onUnauthorized,
    });
  },

  listPlans(token: string, onUnauthorized?: () => void): Promise<PlanResponse[]> {
    return request<PlanResponse[]>('/api/v1/subscriptions/plans', { token, onUnauthorized });
  },

  createPlan(
    token: string,
    payload: { name: string; amount: number; currency: string; billingCycle: BillingCycle },
    onUnauthorized?: () => void
  ): Promise<PlanResponse> {
    return request<PlanResponse>('/api/v1/subscriptions/plans', {
      method: 'POST',
      token,
      body: payload,
      onUnauthorized,
    });
  },

  listSubscriptions(token: string, onUnauthorized?: () => void): Promise<SubscriptionResponse[]> {
    return request<SubscriptionResponse[]>('/api/v1/subscriptions', { token, onUnauthorized });
  },

  createSubscription(
    token: string,
    payload: {
      planId: string;
      subscriberAccountId: string;
      revenueAccountId: string;
      startDate?: string;
    },
    onUnauthorized?: () => void
  ): Promise<SubscriptionResponse> {
    return request<SubscriptionResponse>('/api/v1/subscriptions', {
      method: 'POST',
      token,
      body: payload,
      onUnauthorized,
    });
  },

  cancelSubscription(
    token: string,
    subscriptionId: string,
    onUnauthorized?: () => void
  ): Promise<SubscriptionResponse> {
    return request<SubscriptionResponse>(`/api/v1/subscriptions/${subscriptionId}/cancel`, {
      method: 'POST',
      token,
      onUnauthorized,
    });
  },

  listUsers(token: string, onUnauthorized?: () => void): Promise<UserResponse[]> {
    return request<UserResponse[]>('/api/v1/users', { token, onUnauthorized });
  },

  createUser(
    token: string,
    payload: { email: string; fullName: string; password: string; role: Role },
    onUnauthorized?: () => void
  ): Promise<UserResponse> {
    return request<UserResponse>('/api/v1/users', {
      method: 'POST',
      token,
      body: payload,
      onUnauthorized,
    });
  },

  getReconciliation(token: string, onUnauthorized?: () => void): Promise<ReconciliationReport> {
    return request<ReconciliationReport>('/api/v1/admin/reconciliation', {
      token,
      onUnauthorized,
    });
  },

  listAuditLogs(
    token: string,
    page = 0,
    size = 20,
    onUnauthorized?: () => void
  ): Promise<PageResponse<AuditLogResponse>> {
    return request<PageResponse<AuditLogResponse>>(
      `/api/v1/audit-logs?page=${page}&size=${size}`,
      { token, onUnauthorized }
    );
  },
};
