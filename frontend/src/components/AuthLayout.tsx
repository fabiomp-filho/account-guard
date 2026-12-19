import { Grid, Typography } from 'antd';
import type { ReactNode } from 'react';
import { palette } from '../theme';

const { useBreakpoint } = Grid;

interface AuthLayoutProps {
  title: string;
  children: ReactNode;
}

/**
 * Form on a plain panel at the left; a short statement of what the console does at the right.
 * The right side disappears on narrow screens.
 */
export function AuthLayout({ title, children }: AuthLayoutProps) {
  const screens = useBreakpoint();
  return (
    <div style={{ display: 'flex', minHeight: '100vh', background: palette.paper }}>
      <main
        style={{
          width: screens.md ? 480 : '100%',
          background: palette.surface,
          borderRight: `1px solid ${palette.line}`,
          padding: screens.md ? '40px 56px' : '32px 24px',
          display: 'flex',
          flexDirection: 'column',
        }}
      >
        <Wordmark />
        <div style={{ margin: 'auto 0', paddingBlock: 48 }}>
          <Typography.Title level={1} style={{ fontSize: 28, fontWeight: 600, marginBottom: 32 }}>
            {title}
          </Typography.Title>
          {children}
        </div>
        <Typography.Text type="secondary" style={{ fontSize: 13 }}>
          Your session is kept on the server. This browser stores only a session cookie that scripts cannot read.
        </Typography.Text>
      </main>
      {screens.md && (
        <aside style={{ flex: 1, display: 'flex', alignItems: 'center', padding: '0 8vw' }}>
          <Typography.Paragraph style={{ fontSize: 22, lineHeight: 1.5, maxWidth: 520, color: palette.inkSecondary, margin: 0 }}>
            Every sign-in to your account is checked against the devices and addresses you normally use.
            Anything unfamiliar is flagged here.
          </Typography.Paragraph>
        </aside>
      )}
    </div>
  );
}

export function Wordmark() {
  return (
    <span style={{ fontSize: 17, fontWeight: 600, letterSpacing: '-0.01em', color: palette.ink, whiteSpace: 'nowrap' }}>
      account-guard
    </span>
  );
}
