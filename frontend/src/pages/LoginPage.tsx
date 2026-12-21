import { Alert, Button, Form, Input, Typography } from 'antd';
import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import { webAppConfig } from '../api/config';
import { ApiError } from '../api/http';
import { useInvisibleCaptcha } from '../captcha/useInvisibleCaptcha';
import { AuthLayout } from '../components/AuthLayout';
import { useSession } from '../session/SessionContext';
import { VerifyCodeStep } from './VerifyCodeStep';

interface LoginForm {
  email: string;
  password: string;
}

/** Set by pages that send the user here: a fresh account, or a password change that ended the session. */
export interface LoginLocationState {
  registeredEmail?: string;
  notice?: string;
}

function loginErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return 'Email or password is incorrect.';
    }
  }
  return 'Could not sign in. Check your connection and try again.';
}

export function LoginPage() {
  const { signIn } = useSession();
  const navigate = useNavigate();
  const location = useLocation();
  const { registeredEmail, notice } = (location.state as LoginLocationState | null) ?? {};
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);
  const [captchaSiteKey, setCaptchaSiteKey] = useState<string>();
  const [pendingEmail, setPendingEmail] = useState<string>();
  const captcha = useInvisibleCaptcha(captchaSiteKey);

  useEffect(() => {
    webAppConfig()
      .then((config) => setCaptchaSiteKey(config.captchaSiteKey))
      .catch(() => setCaptchaSiteKey(undefined));
  }, []);

  const onFinish = async ({ email, password }: LoginForm) => {
    setError(undefined);
    setSubmitting(true);
    try {
      const outcome = await signIn(email, password, await captcha.takeToken());
      if (outcome === 'verification-required') {
        setPendingEmail(email);
        return;
      }
      navigate('/', { replace: true });
    } catch (signInError) {
      setError(loginErrorMessage(signInError));
      captcha.reset();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <AuthLayout title={pendingEmail ? 'Check your email' : 'Sign in'}>
      {pendingEmail && (
        <VerifyCodeStep
          email={pendingEmail}
          onVerified={() => navigate('/', { replace: true })}
          onRestart={(message) => {
            setPendingEmail(undefined);
            setError(message);
          }}
        />
      )}
      {/* Kept mounted while the code is entered, so the CAPTCHA widget survives a restart */}
      <div hidden={Boolean(pendingEmail)}>
        {(registeredEmail || notice) && !error && (
          <Alert
            type="info"
            showIcon
            style={{ marginBottom: 24 }}
            title={notice ?? 'Sign in with the password you just chose.'}
          />
        )}
        {error && <Alert type="error" showIcon style={{ marginBottom: 24 }} title={error} />}
        <Form<LoginForm> layout="vertical" requiredMark={false} onFinish={onFinish} initialValues={{ email: registeredEmail }}>
          <Form.Item name="email" label="Email" rules={[{ required: true, message: 'Enter your email.' }]}>
            <Input type="email" autoComplete="email" size="large" autoFocus={!registeredEmail} />
          </Form.Item>
          <Form.Item
            name="password"
            label="Password"
            rules={[{ required: true, message: 'Enter your password.' }]}
            extra={<Link to="/forgot-password">Forgot your password?</Link>}
          >
            <Input.Password autoComplete="current-password" size="large" autoFocus={Boolean(registeredEmail)} />
          </Form.Item>
          <div ref={captcha.containerRef} />
          <Button type="primary" htmlType="submit" size="large" block loading={submitting}>
            Sign in
          </Button>
        </Form>
        <Typography.Paragraph style={{ marginTop: 24 }}>
          New here? <Link to="/register">Create an account</Link>
        </Typography.Paragraph>
      </div>
    </AuthLayout>
  );
}
