export class ApiError extends Error {
  constructor(public status: number, public code: string) {
    super(code);
  }
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set("Content-Type", "application/json");
  const res = await fetch(path, { ...init, headers, credentials: "same-origin" });
  const text = await res.text();
  const body = text ? JSON.parse(text) : undefined;
  if (!res.ok) throw new ApiError(res.status, body?.detail ?? `HTTP_${res.status}`);
  return body as T;
}

export type PaymentMethod = "CARD" | "QR";
export type PaymentStatus = "CREATED" | "SUCCESS" | "FAILED" | "EXPIRED";

export interface PaymentPage {
  paymentId: string;
  method: PaymentMethod;
  merchantName: string;
  amount: number;
  currency: string;
  expiresAt: string;
  status: PaymentStatus;
  redirectUrl: string | null;
  chargedAmount: number | null;
  chargedCurrency: string | null;
  exchangeRate: number | null;
}

export interface PaymentResult {
  status: PaymentStatus;
  failureReason: string | null;
  redirectUrl: string;
  amount: number;
  currency: string;
  chargedAmount: number | null;
  chargedCurrency: string | null;
  exchangeRate: number | null;
}

export interface CardForm {
  pan: string;
  cardholderName: string;
  expiry: string;
  cvv: string;
}

export const getPayment = (id: string) => request<PaymentPage>(`/api/pay/${id}`);

export const payWithCard = (id: string, form: CardForm) =>
  request<PaymentResult>(`/api/pay/${id}`, { method: "POST", body: JSON.stringify(form) });

export const cancelPayment = (id: string) => request<PaymentResult>(`/api/pay/${id}/cancel`, { method: "POST" });

export interface QrPage {
  paymentId: string;
  payload: string;
  merchantName: string;
  accountNumber: string;
  amount: number;
  currency: string;
  chargedAmount: number;
  chargedCurrency: string;
  exchangeRate: number | null;
  expiresAt: string;
}

export const getQr = (id: string) => request<QrPage>(`/api/pay/${id}/qr`);
