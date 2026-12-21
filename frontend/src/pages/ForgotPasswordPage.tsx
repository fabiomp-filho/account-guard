import { Alert, Button, Form, Input, Typography } from 'antd';
import { useState } from 'react';
import { Link } from 'react-router';
import { accountApi } from '../api/account';
import { AuthLayout } from '../components/AuthLayout';

interface ForgotPasswordForm {
  email: string;
}

export function ForgotPasswordPage() {
  const [sentTo, setSentTo] = useState<string>();
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);

  const onFinish = async ({ email }: ForgotPasswordForm) => {
    setError(undefined);
    setSubmitting(true);
    try {
      await accountApi.requestPasswordReset(email);
      setSentTo(email);
    } catch {
      setError('Could not send the link. Check your connection and try again.');
    } finally {
      setSubmitting(false);
    }
  };

  if (sentTo) {
    // Same message whether or not the email has an account
    return (
      <AuthLayout title="Check your email">
        <Typography.Paragraph>
          If <strong>{sentTo}</strong> has an account, we sent it a link to choose a new password.
          The link works once and expires in 30 minutes.
        </Typography.Paragraph>
        <Typography.Paragraph type="secondary">
          Nothing arrived after a few minutes? Check the spam folder, or ask for a new link.
        </Typography.Paragraph>
        <Typography.Paragraph style={{ marginTop: 24 }}>
          <Button type="link" style={{ padding: 0 }} onClick={() => setSentTo(undefined)}>
            Ask for a new link
          </Button>
          <span style={{ margin: '0 12px' }} />
          <Link to="/login">Back to sign in</Link>
        </Typography.Paragraph>
      </AuthLayout>
    );
  }

  return (
    <AuthLayout title="Reset your password">
      <Typography.Paragraph type="secondary" style={{ marginTop: -16, marginBottom: 24 }}>
        Enter the email you sign in with. We will send you a link to choose a new password.
      </Typography.Paragraph>
      {error && <Alert type="error" showIcon style={{ marginBottom: 24 }} title={error} />}
      <Form<ForgotPasswordForm> layout="vertical" requiredMark={false} onFinish={onFinish}>
        <Form.Item
          name="email"
          label="Email"
          rules={[
            { required: true, message: 'Enter your email.' },
            { type: 'email', message: 'Enter a valid email address.' },
          ]}
        >
          <Input type="email" autoComplete="email" size="large" autoFocus />
        </Form.Item>
        <Button type="primary" htmlType="submit" size="large" block loading={submitting}>
          Send reset link
        </Button>
      </Form>
      <Typography.Paragraph style={{ marginTop: 24 }}>
        Remembered it? <Link to="/login">Sign in</Link>
      </Typography.Paragraph>
    </AuthLayout>
  );
}
