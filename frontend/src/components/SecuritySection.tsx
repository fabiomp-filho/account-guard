import { Alert, Button, Form, Input, Modal, Popconfirm, Typography } from 'antd';
import { useState } from 'react';
import { useNavigate } from 'react-router';
import { accountApi } from '../api/account';
import { ApiError } from '../api/http';
import type { LoginLocationState } from '../pages/LoginPage';
import { useSession } from '../session/SessionContext';
import { palette } from '../theme';
import { NewPasswordFields } from './NewPasswordFields';

interface ChangePasswordForm {
  currentPassword: string;
  newPassword: string;
}

function SettingRow({ title, description, action }: { title: string; description: string; action: React.ReactNode }) {
  return (
    <div style={{ display: 'flex', gap: 24, alignItems: 'center', padding: '16px 20px', flexWrap: 'wrap' }}>
      <div style={{ flex: '1 1 320px' }}>
        <Typography.Text strong>{title}</Typography.Text>
        <Typography.Paragraph type="secondary" style={{ margin: '2px 0 0' }}>
          {description}
        </Typography.Paragraph>
      </div>
      {action}
    </div>
  );
}

/** Password change and "sign out everywhere". Both end this session too. */
export function SecuritySection() {
  const navigate = useNavigate();
  const { expire } = useSession();
  const [form] = Form.useForm<ChangePasswordForm>();
  const [changing, setChanging] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string>();

  const leaveWith = (notice: string) => {
    expire();
    const state: LoginLocationState = { notice };
    navigate('/login', { replace: true, state });
  };

  const handleFailure = (failure: unknown, fallback: string) => {
    if (failure instanceof ApiError && failure.status === 401) {
      expire();
      return;
    }
    setError(failure instanceof ApiError && failure.status === 400 ? failure.detail ?? fallback : fallback);
  };

  const changePassword = async ({ currentPassword, newPassword }: ChangePasswordForm) => {
    setError(undefined);
    setSubmitting(true);
    try {
      await accountApi.changePassword(currentPassword, newPassword);
      leaveWith('Password changed and every device signed out. Sign in with your new password.');
    } catch (failure) {
      handleFailure(failure, 'Could not change the password. Try again.');
    } finally {
      setSubmitting(false);
    }
  };

  const signOutEverywhere = async () => {
    try {
      await accountApi.signOutEverywhere();
      leaveWith('You were signed out of every device.');
    } catch (failure) {
      handleFailure(failure, 'Could not sign out the other devices. Try again.');
    }
  };

  const closeModal = () => {
    setChanging(false);
    setError(undefined);
    form.resetFields();
  };

  return (
    <>
      <div style={{ border: `1px solid ${palette.line}`, borderRadius: 4, background: palette.surface }}>
        <SettingRow
          title="Password"
          description="Changing it signs out every device, this one included."
          action={<Button onClick={() => setChanging(true)}>Change password</Button>}
        />
        <div style={{ borderTop: `1px solid ${palette.line}` }} />
        <SettingRow
          title="Signed-in devices"
          description="Lost a device or signed in somewhere you shouldn't have? End every session at once."
          action={
            <Popconfirm
              title="Sign out of every device?"
              description="This browser is signed out too."
              okText="Sign out everywhere"
              okButtonProps={{ danger: true }}
              cancelText="Cancel"
              onConfirm={signOutEverywhere}
            >
              <Button danger>Sign out everywhere</Button>
            </Popconfirm>
          }
        />
      </div>
      {error && !changing && <Alert type="error" showIcon style={{ marginTop: 16 }} title={error} />}

      <Modal
        title="Change password"
        open={changing}
        onCancel={closeModal}
        okText="Change password"
        okButtonProps={{ htmlType: 'submit', loading: submitting }}
        destroyOnHidden
        modalRender={(dialog) => (
          <Form<ChangePasswordForm> form={form} layout="vertical" requiredMark={false} onFinish={changePassword}>
            {dialog}
          </Form>
        )}
      >
        {error && <Alert type="error" showIcon style={{ marginBottom: 16 }} title={error} />}
        <Form.Item
          name="currentPassword"
          label="Current password"
          rules={[{ required: true, message: 'Enter your current password.' }]}
        >
          <Input.Password autoComplete="current-password" size="large" autoFocus />
        </Form.Item>
        <NewPasswordFields />
      </Modal>
    </>
  );
}
