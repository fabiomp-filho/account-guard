import { Button, Grid, Layout, Typography } from 'antd';
import { useState } from 'react';
import type { UserProfile } from '../api/account';
import { palette } from '../theme';
import { Wordmark } from './AuthLayout';

const { useBreakpoint } = Grid;

interface AppHeaderProps {
  user: UserProfile;
  onSignOut: () => Promise<void>;
}

export function AppHeader({ user, onSignOut }: AppHeaderProps) {
  const screens = useBreakpoint();
  const [signingOut, setSigningOut] = useState(false);

  const signOut = async () => {
    setSigningOut(true);
    await onSignOut();
  };

  return (
    <Layout.Header
      style={{
        display: 'flex',
        alignItems: 'center',
        gap: 16,
        padding: screens.md ? '0 32px' : '0 16px',
        borderBottom: `1px solid ${palette.line}`,
      }}
    >
      <Wordmark />
      <span style={{ flex: 1 }} />
      {screens.sm && (
        <Typography.Text ellipsis style={{ maxWidth: 320 }}>
          {user.displayName} <Typography.Text type="secondary">{user.email}</Typography.Text>
        </Typography.Text>
      )}
      <Button onClick={signOut} loading={signingOut}>
        Sign out
      </Button>
    </Layout.Header>
  );
}
