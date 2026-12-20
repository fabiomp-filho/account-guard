import { Alert, Button, Input, Typography } from 'antd';
import { useState } from 'react';
import { ApiError } from '../api/http';
import { useSession } from '../session/SessionContext';

const CODE_LENGTH = 6;

interface VerifyCodeStepProps {
  email: string;
  onVerified: () => void;
  onRestart: (message: string) => void;
}

/** Shown only after a correct password, when the sign-in also needs the emailed code. */
export function VerifyCodeStep({ email, onVerified, onRestart }: VerifyCodeStepProps) {
  const { verifyCode } = useSession();
  const [code, setCode] = useState('');
  const [error, setError] = useState<string>();
  const [verifying, setVerifying] = useState(false);

  const submit = async (value: string) => {
    if (value.length !== CODE_LENGTH) return;
    setError(undefined);
    setVerifying(true);
    try {
      await verifyCode(value);
      onVerified();
    } catch (verifyError) {
      if (verifyError instanceof ApiError && verifyError.status === 400) {
        setError('That code is not right. Check the latest email and try again.');
        setCode('');
      } else {
        onRestart('The code expired or was entered wrong too many times. Sign in again to get a new one.');
      }
    } finally {
      setVerifying(false);
    }
  };

  return (
    <>
      <Typography.Paragraph>
        We sent a {CODE_LENGTH}-digit code to <Typography.Text strong>{email}</Typography.Text>. It expires in 10 minutes.
      </Typography.Paragraph>
      {error && <Alert type="error" showIcon style={{ marginBottom: 24 }} title={error} />}
      <Input.OTP
        length={CODE_LENGTH}
        size="large"
        value={code}
        onChange={(value) => {
          setCode(value);
          void submit(value);
        }}
        disabled={verifying}
        autoFocus
      />
      <Button
        type="primary"
        size="large"
        block
        style={{ marginTop: 24 }}
        loading={verifying}
        disabled={code.length !== CODE_LENGTH}
        onClick={() => void submit(code)}
      >
        Verify
      </Button>
    </>
  );
}
