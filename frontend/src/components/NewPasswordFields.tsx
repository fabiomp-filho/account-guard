import { Form, Input } from 'antd';

// Same limits as auth-service (BCrypt reads at most 72 bytes)
export const MIN_PASSWORD_LENGTH = 8;
export const MAX_PASSWORD_LENGTH = 72;

export const newPasswordRules = [
  { required: true, message: 'Choose a password.' },
  { min: MIN_PASSWORD_LENGTH, message: `Use at least ${MIN_PASSWORD_LENGTH} characters.` },
  { max: MAX_PASSWORD_LENGTH, message: `Use at most ${MAX_PASSWORD_LENGTH} characters.` },
];

/** New password plus a confirmation field; the form values are `newPassword` and `confirmPassword`. */
export function NewPasswordFields({ autoFocus = false }: { autoFocus?: boolean }) {
  return (
    <>
      <Form.Item
        name="newPassword"
        label="New password"
        extra={`At least ${MIN_PASSWORD_LENGTH} characters.`}
        rules={newPasswordRules}
      >
        <Input.Password autoComplete="new-password" size="large" autoFocus={autoFocus} />
      </Form.Item>
      <Form.Item
        name="confirmPassword"
        label="Repeat new password"
        dependencies={['newPassword']}
        rules={[
          { required: true, message: 'Repeat the new password.' },
          ({ getFieldValue }) => ({
            validator: (_, value) =>
              !value || value === getFieldValue('newPassword')
                ? Promise.resolve()
                : Promise.reject(new Error('The passwords do not match.')),
          }),
        ]}
      >
        <Input.Password autoComplete="new-password" size="large" />
      </Form.Item>
    </>
  );
}
