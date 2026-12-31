export type Role = "DRIVER" | "ADMIN";

export interface Me {
  id: string;
  email: string;
  fullName: string;
  role: Role;
  mustChangePassword: boolean;
}

export interface Zone {
  id: string;
  code: string;
  name: string;
  type: "ZONE" | "LOCATION";
  address: string | null;
  color: string;
  currency: string;
  regularUnitMinutes: number;
  regularUnitPrice: number;
  maxRegularUnits: number;
  extendedUnitMinutes: number;
  extendedUnitPrice: number;
  maxExtendedUnits: number;
  billingStart: string;
  billingEnd: string;
  billingOpen: boolean;
}

export interface Quote {
  units: number;
  minutes: number;
  amount: number;
  currency: string;
  billingOpen: boolean;
}

export interface Vehicle {
  id: string;
  plate: string;
}

export type OrderStatus = "PENDING" | "PAID" | "FAILED";

export interface Order {
  id: string;
  type: "INITIAL" | "EXTENSION";
  status: OrderStatus;
  failureReason: string | null;
  zoneId: string;
  zoneName: string;
  zoneColor: string;
  plate: string;
  units: number;
  minutes: number;
  amount: number;
  currency: string;
  checkoutUrl: string | null;
  expiresAt: string;
  paymentMethod: string | null;
  globalTransactionId: string | null;
  refunded: boolean;
  createdAt: string;
  paidAt: string | null;
  sessionStartsAt: string | null;
  sessionEndsAt: string | null;
}

export interface ExtensionOffer {
  unitKind: "REGULAR" | "EXTENDED";
  minutes: number;
  amount: number;
  currency: string;
}

export interface Session {
  id: string;
  zoneName: string;
  zoneColor: string;
  plate: string;
  startsAt: string;
  endsAt: string;
  extension: ExtensionOffer | null;
}
