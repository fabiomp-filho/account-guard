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

export interface VerificationRequired {
  verificationRequired: true;
}

export type LoginResponse = UserProfile | VerificationRequired;

export const needsVerification = (response: LoginResponse): response is VerificationRequired =>
  'verificationRequired' in response && response.verificationRequired;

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
    request<LoginResponse>('/bff/auth/login', {
      method: 'POST',
      headers: captchaToken ? { [CAPTCHA_TOKEN_HEADER]: captchaToken } : undefined,
      body: JSON.stringify({ email, password }),
    }),
  register: (displayName: string, email: string, password: string) =>
    request<void>('/bff/auth/register', {
      method: 'POST',
      body: JSON.stringify({ displayName, email, password }),
    }),
  verify: (code: string) =>
    request<UserProfile>('/bff/auth/verify', { method: 'POST', body: JSON.stringify({ code }) }),
  logout: () => request<void>('/bff/auth/logout', { method: 'POST' }),
  requestPasswordReset: (email: string) =>
    request<void>('/bff/auth/password-resets', { method: 'POST', body: JSON.stringify({ email }) }),
  resetPassword: (token: string, newPassword: string) =>
    request<void>('/bff/auth/password-resets/confirm', {
      method: 'POST',
      body: JSON.stringify({ token, newPassword }),
    }),
  changePassword: (currentPassword: string, newPassword: string) =>
    request<void>('/bff/account/password', {
      method: 'POST',
      body: JSON.stringify({ currentPassword, newPassword }),
    }),
  signOutEverywhere: () => request<void>('/bff/account/sign-out-everywhere', { method: 'POST' }),
  recentLogins: () => request<LoginActivity[]>('/bff/logins?limit=20'),
  devices: () => request<KnownDevice[]>('/bff/devices'),
};
