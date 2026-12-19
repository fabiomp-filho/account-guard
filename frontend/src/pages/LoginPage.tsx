import { Alert, Button, Form, Input, Typography } from 'antd';
import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import { ApiError } from '../api/http';
import { AuthLayout } from '../components/AuthLayout';
import { useSession } from '../session/SessionContext';

interface LoginForm {
  email: string;
  password: string;
}

interface LoginLocationState {
  registeredEmail?: string;
}

const SECONDS_PER_MINUTE = 60;

function loginErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return 'Email or password is incorrect.';
    }
    if (error.status === 429) {
      const minutes = Math.max(1, Math.ceil((error.retryAfterSeconds ?? SECONDS_PER_MINUTE) / SECONDS_PER_MINUTE));
      return `Too many failed attempts. Try again in ${minutes} ${minutes === 1 ? 'minute' : 'minutes'}.`;
    }
  }
  return 'Could not sign in. Check your connection and try again.';
}

export function LoginPage() {
  const { signIn } = useSession();
  const navigate = useNavigate();
  const location = useLocation();
  const registeredEmail = (location.state as LoginLocationState | null)?.registeredEmail;
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);

  const onFinish = async ({ email, password }: LoginForm) => {
    setError(undefined);
    setSubmitting(true);
    try {
      await signIn(email, password);
      navigate('/', { replace: true });
    } catch (signInError) {
      setError(loginErrorMessage(signInError));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout title="Sign in">
      {registeredEmail && !error && (
        <Alert type="success" showIcon style={{ marginBottom: 24 }} title="Account created. Sign in to continue." />
      )}
      {error && <Alert type="error" showIcon style={{ marginBottom: 24 }} title={error} />}
      <Form<LoginForm> layout="vertical" requiredMark={false} onFinish={onFinish} initialValues={{ email: registeredEmail }}>
        <Form.Item name="email" label="Email" rules={[{ required: true, message: 'Enter your email.' }]}>
          <Input type="email" autoComplete="email" size="large" autoFocus={!registeredEmail} />
        </Form.Item>
        <Form.Item name="password" label="Password" rules={[{ required: true, message: 'Enter your password.' }]}>
          <Input.Password autoComplete="current-password" size="large" autoFocus={Boolean(registeredEmail)} />
        </Form.Item>
        <Button type="primary" htmlType="submit" size="large" block loading={submitting}>
          Sign in
        </Button>
      </Form>
      <Typography.Paragraph style={{ marginTop: 24 }}>
        New here? <Link to="/register">Create an account</Link>
      </Typography.Paragraph>
    </AuthLayout>
  );
}
