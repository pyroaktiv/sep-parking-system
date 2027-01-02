export type Role = "ADMIN" | "CLIENT";
export type TransactionStatus = "CREATED" | "PENDING" | "SUCCESS" | "FAILED" | "ERROR" | "EXPIRED";

export interface Me {
  id: string;
  username: string;
  fullName: string;
  role: Role;
  clientId: string | null;
  clientName: string | null;
  mustChangePassword: boolean;
  mfaEnabled: boolean;
}

export interface MfaSetup {
  secret: string;
  otpAuthUri: string;
}

export interface Account {
  id: string;
  username: string;
  fullName: string;
  role: Role;
  clientName: string | null;
  active: boolean;
  mfaEnabled: boolean;
  lockedUntil: string | null;
  lastLoginAt: string | null;
}

export interface CheckoutMethod {
  code: string;
  name: string;
  hasLogo: boolean;
}

export interface CheckoutView {
  transactionId: string;
  merchantName: string;
  description: string | null;
  amount: number;
  currency: string;
  expiresAt: string;
  status: TransactionStatus;
  selectedMethod: string | null;
  redirectUrl: string | null;
  merchantUrl: string | null;
  methods: CheckoutMethod[];
}

export interface ReturnView {
  transactionId: string;
  status: TransactionStatus;
  merchantUrl: string | null;
  errorUrl: string;
}

export interface Setting {
  key: string;
  label: string;
  required: boolean;
}

export interface Subscription {
  methodCode: string;
  methodName: string;
  active: boolean;
  methodActive: boolean;
  settings: Record<string, string>;
  settingsSchema: Setting[];
}

export interface Merchant {
  id: string;
  clientId: string;
  clientName: string;
  merchantCode: string;
  name: string;
  webhookUrl: string;
  successUrl: string;
  failedUrl: string;
  errorUrl: string;
  active: boolean;
  previousKeyValidUntil: string | null;
  subscriptions: Subscription[];
}

export interface UserSummary {
  id: string;
  username: string;
  fullName: string;
  mustChangePassword: boolean;
  lastLoginAt: string | null;
}

export interface Client {
  id: string;
  name: string;
  active: boolean;
  users: UserSummary[];
  merchants: Merchant[];
}

export interface CreatedUser {
  clientId: string;
  username: string;
  temporaryPassword: string;
}

export interface ApiKey {
  merchantCode: string;
  apiKey: string;
  previousKeyValidUntil: string | null;
}

export interface PaymentMethod {
  id: string;
  code: string;
  name: string;
  baseUrl: string;
  logoUrl: string | null;
  settingsSchema: Setting[];
  active: boolean;
}

export interface AuditEntry {
  id: number;
  occurredAt: string;
  actorType: string;
  actorId: string | null;
  action: string;
  entityType: string | null;
  entityId: string | null;
  outcome: "SUCCESS" | "FAILURE";
  sourceIp: string | null;
  details: Record<string, unknown> | null;
}

export interface AuditPage {
  entries: AuditEntry[];
  page: number;
  hasNext: boolean;
}

export interface Transaction {
  id: string;
  merchantCode: string;
  merchantName: string;
  merchantOrderId: string;
  amount: number;
  currency: string;
  description: string | null;
  status: TransactionStatus;
  failureReason: string | null;
  paymentMethod: string | null;
  stan: string | null;
  externalId: string | null;
  globalTransactionId: string | null;
  occurredAt: string | null;
  createdAt: string;
  expiresAt: string;
  webhookStatus: "PENDING" | "DELIVERED" | "FAILED" | null;
  webhookAttempts: number;
  webhookLastError: string | null;
  refundStatus: "REQUESTED" | "COMPLETED" | "FAILED" | null;
  externalRefundId: string | null;
}
