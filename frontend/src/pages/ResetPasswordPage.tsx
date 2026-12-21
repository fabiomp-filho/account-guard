import { Alert, Button, Form, Typography } from 'antd';
import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { accountApi } from '../api/account';
import { ApiError } from '../api/http';
import { AuthLayout } from '../components/AuthLayout';
import { NewPasswordFields } from '../components/NewPasswordFields';
import { useSession } from '../session/SessionContext';
import type { LoginLocationState } from './LoginPage';

const RESET_TOKEN_PARAMETER = 'token';
const INVALID_LINK = 'This link is invalid or has expired. Ask for a new one.';

interface ResetPasswordForm {
  newPassword: string;
}

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get(RESET_TOKEN_PARAMETER);
  const navigate = useNavigate();
  const { expire } = useSession();
  const [error, setError] = useState<string | undefined>(token ? undefined : INVALID_LINK);
  const [submitting, setSubmitting] = useState(false);

  const onFinish = async ({ newPassword }: ResetPasswordForm) => {
    if (!token) {
      return;
    }
    setError(undefined);
    setSubmitting(true);
    try {
      await accountApi.resetPassword(token, newPassword);
      // Resetting signs out every device, this browser included
      expire();
      const state: LoginLocationState = { notice: 'Password changed. Sign in with your new password.' };
      navigate('/login', { replace: true, state });
    } catch (resetError) {
      setError(resetError instanceof ApiError && resetError.status === 400
        ? INVALID_LINK
        : 'Could not change the password. Check your connection and try again.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout title="Choose a new password">
      {error && (
        <Alert
          type="error"
          showIcon
          style={{ marginBottom: 24 }}
          title={error}
          action={error === INVALID_LINK ? <Link to="/forgot-password">New link</Link> : undefined}
        />
      )}
      {token && (
        <>
          <Typography.Paragraph type="secondary" style={{ marginTop: -16, marginBottom: 24 }}>
            Every device signed in to your account will be signed out.
          </Typography.Paragraph>
          <Form<ResetPasswordForm> layout="vertical" requiredMark={false} onFinish={onFinish}>
            <NewPasswordFields autoFocus />
            <Button type="primary" htmlType="submit" size="large" block loading={submitting}>
              Change password
            </Button>
          </Form>
        </>
      )}
      <Typography.Paragraph style={{ marginTop: 24 }}>
        <Link to="/login">Back to sign in</Link>
      </Typography.Paragraph>
    </AuthLayout>
  );
}
