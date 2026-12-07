import { BANK_URL } from "./config";

let token: string | null = null;
let onUnauthorized: () => void = () => undefined;

export class ApiError extends Error {
  constructor(public status: number, public code: string, public body?: unknown) {
    super(code);
  }
}

export interface Account {
  id: string;
  accountNumber: string;
  currency: string;
  available: number;
}

export interface User {
  id: string;
  username: string;
  fullName: string;
  accounts: Account[];
}

export interface QrPreview {
  paymentId: string;
  recipientName: string;
  recipientAccount: string;
  amount: number;
  currency: string;
  purpose: string | null;
  reference: string | null;
  expiresAt: string;
}

export interface QrPaymentResult {
  paymentId: string;
  status: "CREATED" | "SUCCESS" | "FAILED" | "EXPIRED";
  failureReason: string | null;
  amount: number;
  currency: string;
  globalTransactionId: string | null;
  executedAt: string | null;
}

export function setUnauthorizedHandler(handler: () => void) {
  onUnauthorized = handler;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: "application/json" };
  if (init.body) headers["Content-Type"] = "application/json";
  if (token) headers["X-Auth-Token"] = token;

  let res: Response;
  try {
    res = await fetch(`${BANK_URL}${path}`, { ...init, headers });
  } catch {
    throw new ApiError(0, "NETWORK");
  }
  const issued = res.headers.get("X-Auth-Token");
  if (issued !== null) token = issued || null;

  const text = await res.text();
  const body = text ? JSON.parse(text) : undefined;
  if (res.status === 401 && path !== "/api/mobile/login") {
    token = null;
    onUnauthorized();
  }
  if (!res.ok) {
    throw new ApiError(res.status, body?.error ?? body?.failureReason ?? `HTTP_${res.status}`, body);
  }
  return body as T;
}

export const login = (username: string, password: string) =>
  request<User>("/api/mobile/login", { method: "POST", body: JSON.stringify({ username, password }) });

export const me = () => request<User>("/api/mobile/me");

export async function logout() {
  try {
    await request<void>("/api/mobile/logout", { method: "POST" });
  } finally {
    token = null;
  }
}

export const previewQr = (payload: string) =>
  request<QrPreview>("/api/mobile/qr/preview", { method: "POST", body: JSON.stringify({ payload }) });

export async function payQr(payload: string, accountId: string): Promise<QrPaymentResult> {
  try {
    return await request<QrPaymentResult>("/api/mobile/qr/pay", {
      method: "POST",
      body: JSON.stringify({ payload, accountId }),
    });
  } catch (e) {
    if (e instanceof ApiError && e.status === 422 && (e.body as QrPaymentResult | undefined)?.failureReason) {
      return e.body as QrPaymentResult;
    }
    throw e;
  }
}
