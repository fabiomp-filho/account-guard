import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { accountApi, needsVerification, type UserProfile } from '../api/account';
import { identifyDevice } from '../device/signals';

export type SignInOutcome = 'signed-in' | 'verification-required';

interface SessionState {
  user: UserProfile | null;
  loading: boolean;
  signIn: (email: string, password: string, captchaToken: string | undefined) => Promise<SignInOutcome>;
  verifyCode: (code: string) => Promise<void>;
  signOut: () => Promise<void>;
  expire: () => void;
}

const SessionContext = createContext<SessionState | null>(null);

export function SessionProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    identifyDevice()
      .then(() => accountApi.session())
      .then(setUser)
      .catch(() => setUser(null))
      .finally(() => setLoading(false));
  }, []);

  const signIn = useCallback(async (email: string, password: string, captchaToken: string | undefined) => {
    const response = await accountApi.login(email, password, captchaToken);
    if (needsVerification(response)) {
      return 'verification-required' as const;
    }
    setUser(response);
    return 'signed-in' as const;
  }, []);

  const verifyCode = useCallback(async (code: string) => {
    setUser(await accountApi.verify(code));
  }, []);

  const signOut = useCallback(async () => {
    await accountApi.logout().finally(() => setUser(null));
  }, []);

  const expire = useCallback(() => setUser(null), []);

  const value = useMemo(
    () => ({ user, loading, signIn, verifyCode, signOut, expire }),
    [user, loading, signIn, verifyCode, signOut, expire],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}

export function useSession(): SessionState {
  const session = useContext(SessionContext);
  if (!session) {
    throw new Error('useSession must be used inside SessionProvider');
  }
  return session;
}
