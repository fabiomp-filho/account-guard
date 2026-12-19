import { Spin } from 'antd';
import type { ReactNode } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router';
import { ActivityPage } from './pages/ActivityPage';
import { LoginPage } from './pages/LoginPage';
import { RegisterPage } from './pages/RegisterPage';
import { useSession } from './session/SessionContext';

function RequireSession({ children }: { children: ReactNode }) {
  const { user } = useSession();
  return user ? children : <Navigate to="/login" replace />;
}

function GuestOnly({ children }: { children: ReactNode }) {
  const { user } = useSession();
  return user ? <Navigate to="/" replace /> : children;
}

export function App() {
  const { loading } = useSession();
  if (loading) {
    return <Spin fullscreen />;
  }
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<RequireSession><ActivityPage /></RequireSession>} />
        <Route path="/login" element={<GuestOnly><LoginPage /></GuestOnly>} />
        <Route path="/register" element={<GuestOnly><RegisterPage /></GuestOnly>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  );
}
