import { Alert, Button, Empty, Grid, Layout, Table, Tooltip, Typography } from 'antd';
import type { TableColumnsType } from 'antd';
import { useCallback, useEffect, useState } from 'react';
import { accountApi, type KnownDevice, type LoginActivity } from '../api/account';
import { ApiError } from '../api/http';
import { AppHeader } from '../components/AppHeader';
import { RiskTag } from '../components/RiskTag';
import { SecuritySection } from '../components/SecuritySection';
import { browserName, describeReasons, formatDateTime, formatRelative, shortDeviceId } from '../format';
import { useSession } from '../session/SessionContext';
import { palette } from '../theme';

const CONTENT_MAX_WIDTH = 1120;
const { useBreakpoint } = Grid;

function DeviceName({ id, current }: { id: string; current: boolean }) {
  return (
    <Tooltip title={id}>
      <span>{current ? 'This browser' : shortDeviceId(id)}</span>
    </Tooltip>
  );
}

function When({ iso }: { iso: string }) {
  return (
    <Tooltip title={formatDateTime(iso)}>
      <span>{formatRelative(iso)}</span>
    </Tooltip>
  );
}

const loginColumns: TableColumnsType<LoginActivity> = [
  { title: 'When', dataIndex: 'occurredAt', render: (iso: string) => <When iso={iso} />, width: 160 },
  { title: 'Device', key: 'device', render: (_, login) => <DeviceName id={login.deviceId} current={login.currentDevice} /> },
  { title: 'IP address', dataIndex: 'ipAddress', className: 'tabular' },
  {
    title: 'Browser',
    dataIndex: 'userAgent',
    render: (userAgent: string | null) => <Tooltip title={userAgent}>{browserName(userAgent)}</Tooltip>,
  },
  {
    title: 'Risk',
    key: 'risk',
    render: (_, login) => (
      <span style={{ display: 'inline-flex', gap: 12, alignItems: 'center' }}>
        <RiskTag level={login.riskLevel} />
        <Typography.Text type="secondary">{describeReasons(login.reasons)}</Typography.Text>
      </span>
    ),
  },
];

const deviceColumns: TableColumnsType<KnownDevice> = [
  { title: 'Device', key: 'device', render: (_, device) => <DeviceName id={device.deviceId} current={device.currentDevice} /> },
  {
    title: 'Browser',
    dataIndex: 'lastUserAgent',
    render: (userAgent: string | null) => <Tooltip title={userAgent}>{browserName(userAgent)}</Tooltip>,
  },
  { title: 'Last IP address', dataIndex: 'lastIpAddress', className: 'tabular' },
  { title: 'Last seen', dataIndex: 'lastSeenAt', render: (iso: string) => <When iso={iso} /> },
  { title: 'First seen', dataIndex: 'firstSeenAt', render: (iso: string) => formatDateTime(iso) },
];

/** The one prominent element: where the latest sign-in came from, and a warning when it looks risky. */
function LatestSignIn({ login }: { login: LoginActivity | undefined }) {
  const screens = useBreakpoint();
  const headlineSize = screens.md ? 28 : 22;
  if (!login) {
    return (
      <Typography.Title level={1} style={{ fontSize: headlineSize, fontWeight: 500, margin: 0 }}>
        No sign-ins recorded yet.
      </Typography.Title>
    );
  }
  const device = login.currentDevice ? 'this browser' : `device ${shortDeviceId(login.deviceId)}`;
  return (
    <>
      <Typography.Title level={1} style={{ fontSize: headlineSize, fontWeight: 500, margin: 0, lineHeight: 1.35 }}>
        Last sign-in {formatRelative(login.occurredAt)} from {device}, <span className="tabular">{login.ipAddress}</span>.
      </Typography.Title>
      {login.riskLevel === 'HIGH' && (
        <Alert
          type="error"
          showIcon
          style={{ marginTop: 20, maxWidth: 720 }}
          title="This sign-in came from a device not seen on your account before."
          description="If it wasn't you, sign out now and check the devices listed below."
        />
      )}
    </>
  );
}

function Section({ title, action, children }: { title: string; action?: React.ReactNode; children: React.ReactNode }) {
  return (
    <section style={{ marginTop: 48 }}>
      <div style={{ display: 'flex', alignItems: 'baseline', justifyContent: 'space-between', marginBottom: 16 }}>
        <Typography.Title level={2} style={{ fontSize: 18, fontWeight: 600, margin: 0 }}>
          {title}
        </Typography.Title>
        {action}
      </div>
      {children}
    </section>
  );
}

export function ActivityPage() {
  const screens = useBreakpoint();
  const { user, signOut, expire } = useSession();
  const [logins, setLogins] = useState<LoginActivity[]>([]);
  const [devices, setDevices] = useState<KnownDevice[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string>();

  const load = useCallback(async () => {
    setLoading(true);
    setLoadError(undefined);
    try {
      const [recentLogins, knownDevices] = await Promise.all([accountApi.recentLogins(), accountApi.devices()]);
      setLogins(recentLogins);
      setDevices(knownDevices);
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) {
        expire();
        return;
      }
      setLoadError('Could not load your account activity. Refresh to try again.');
    } finally {
      setLoading(false);
    }
  }, [expire]);

  useEffect(() => {
    void load();
  }, [load]);

  if (!user) {
    return null;
  }

  const refreshButton = (
    <Button onClick={() => void load()} loading={loading}>
      Refresh
    </Button>
  );

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <AppHeader user={user} onSignOut={signOut} />
      <Layout.Content style={{ padding: screens.md ? '40px 32px 64px' : '24px 16px 48px' }}>
        <div style={{ maxWidth: CONTENT_MAX_WIDTH }}>
          {!loading && <LatestSignIn login={logins[0]} />}
          {loadError && <Alert type="error" showIcon style={{ marginTop: 24 }} title={loadError} />}

          <Section title="Sign-ins" action={refreshButton}>
            <Table<LoginActivity>
              rowKey={(login) => `${login.occurredAt}-${login.deviceId}`}
              columns={loginColumns}
              dataSource={logins}
              loading={loading}
              pagination={false}
              scroll={{ x: 760 }}
              style={{ border: `1px solid ${palette.line}`, borderRadius: 4 }}
              locale={{
                emptyText: (
                  <Empty
                    image={Empty.PRESENTED_IMAGE_SIMPLE}
                    description="Sign-ins show up here a few seconds after they happen. Refresh to check again."
                  />
                ),
              }}
            />
          </Section>

          <Section title="Devices">
            <Table<KnownDevice>
              rowKey="deviceId"
              columns={deviceColumns}
              dataSource={devices}
              loading={loading}
              pagination={false}
              scroll={{ x: 680 }}
              style={{ border: `1px solid ${palette.line}`, borderRadius: 4 }}
              locale={{ emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="No devices yet." /> }}
            />
          </Section>

          <Section title="Security">
            <SecuritySection />
          </Section>
        </div>
      </Layout.Content>
    </Layout>
  );
}
