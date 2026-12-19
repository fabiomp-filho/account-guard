import { request } from './http';

export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';
export type RiskReason = 'NEW_DEVICE' | 'IP_ADDRESS_CHANGED';

export interface UserProfile {
  id: string;
  email: string;
  displayName: string;
  createdAt: string;
}

export interface LoginActivity {
  deviceId: string;
  ipAddress: string;
  userAgent: string | null;
  occurredAt: string;
  riskLevel: RiskLevel;
  reasons: RiskReason[];
}

export interface KnownDevice {
  deviceId: string;
  lastIpAddress: string;
  lastUserAgent: string | null;
  firstSeenAt: string;
  lastSeenAt: string;
}

const DEVICE_ID_STORAGE_KEY = 'account-guard.device-id';

/** Stable id for this browser, generated once. It identifies the device, it is not a secret. */
export function deviceId(): string {
  let id = localStorage.getItem(DEVICE_ID_STORAGE_KEY);
  if (!id) {
    id = crypto.randomUUID();
    localStorage.setItem(DEVICE_ID_STORAGE_KEY, id);
  }
  return id;
}

export const accountApi = {
  session: () => request<UserProfile>('/bff/session'),
  login: (email: string, password: string) =>
    request<UserProfile>('/bff/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password, deviceId: deviceId() }),
    }),
  register: (displayName: string, email: string, password: string) =>
    request<UserProfile>('/bff/auth/register', {
      method: 'POST',
      body: JSON.stringify({ displayName, email, password }),
    }),
  logout: () => request<void>('/bff/auth/logout', { method: 'POST' }),
  recentLogins: () => request<LoginActivity[]>('/bff/logins?limit=20'),
  devices: () => request<KnownDevice[]>('/bff/devices'),
};
