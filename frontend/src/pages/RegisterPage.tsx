import { Alert, Button, Form, Input, Typography } from 'antd';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { accountApi } from '../api/account';
import { ApiError } from '../api/http';
import { AuthLayout } from '../components/AuthLayout';

interface RegisterForm {
  displayName: string;
  email: string;
  password: string;
}

const MIN_PASSWORD_LENGTH = 8;
const MAX_PASSWORD_LENGTH = 72;

function registerErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.status === 409) {
    return 'An account with this email already exists. Sign in instead.';
  }
  if (error instanceof ApiError && error.status === 400) {
    return 'Check the highlighted fields and try again.';
  }
  return 'Could not create the account. Check your connection and try again.';
}

export function RegisterPage() {
  const navigate = useNavigate();
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);

  const onFinish = async ({ displayName, email, password }: RegisterForm) => {
    setError(undefined);
    setSubmitting(true);
    try {
      const user = await accountApi.register(displayName, email, password);
      navigate('/login', { state: { registeredEmail: user.email } });
    } catch (registerError) {
      setError(registerErrorMessage(registerError));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout title="Create an account">
      {error && <Alert type="error" showIcon style={{ marginBottom: 24 }} title={error} />}
      <Form<RegisterForm> layout="vertical" requiredMark={false} onFinish={onFinish}>
        <Form.Item name="displayName" label="Name" rules={[{ required: true, message: 'Enter your name.' }]}>
          <Input autoComplete="name" size="large" autoFocus maxLength={100} />
        </Form.Item>
        <Form.Item
          name="email"
          label="Email"
          rules={[
            { required: true, message: 'Enter your email.' },
            { type: 'email', message: 'Enter a valid email address.' },
          ]}
        >
          <Input type="email" autoComplete="email" size="large" />
        </Form.Item>
        <Form.Item
          name="password"
          label="Password"
          extra={`At least ${MIN_PASSWORD_LENGTH} characters.`}
          rules={[
            { required: true, message: 'Choose a password.' },
            { min: MIN_PASSWORD_LENGTH, message: `Use at least ${MIN_PASSWORD_LENGTH} characters.` },
            { max: MAX_PASSWORD_LENGTH, message: `Use at most ${MAX_PASSWORD_LENGTH} characters.` },
          ]}
        >
          <Input.Password autoComplete="new-password" size="large" />
        </Form.Item>
        <Button type="primary" htmlType="submit" size="large" block loading={submitting}>
          Create account
        </Button>
      </Form>
      <Typography.Paragraph style={{ marginTop: 24 }}>
        Already have an account? <Link to="/login">Sign in</Link>
      </Typography.Paragraph>
    </AuthLayout>
  );
}
