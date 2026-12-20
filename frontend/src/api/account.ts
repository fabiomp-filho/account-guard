import { CAPTCHA_TOKEN_HEADER, request } from './http';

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
  currentDevice: boolean;
  ipAddress: string;
  userAgent: string | null;
  occurredAt: string;
  riskLevel: RiskLevel;
  reasons: RiskReason[];
}

export interface KnownDevice {
  deviceId: string;
  currentDevice: boolean;
  lastIpAddress: string;
  lastUserAgent: string | null;
  firstSeenAt: string;
  lastSeenAt: string;
}

export const accountApi = {
  session: () => request<UserProfile>('/bff/session'),
  login: (email: string, password: string, captchaToken: string | undefined) =>
    request<UserProfile>('/bff/auth/login', {
      method: 'POST',
      headers: captchaToken ? { [CAPTCHA_TOKEN_HEADER]: captchaToken } : undefined,
      body: JSON.stringify({ email, password }),
    }),
  register: (displayName: string, email: string, password: string) =>
    request<void>('/bff/auth/register', {
      method: 'POST',
      body: JSON.stringify({ displayName, email, password }),
    }),
  logout: () => request<void>('/bff/auth/logout', { method: 'POST' }),
  recentLogins: () => request<LoginActivity[]>('/bff/logins?limit=20'),
  devices: () => request<KnownDevice[]>('/bff/devices'),
};
