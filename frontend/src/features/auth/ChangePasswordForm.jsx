import Alert from '../../components/ui/Alert.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useAuth } from '../../hooks/useAuth.js'
import { useForm } from '../../hooks/useForm.js'
import { onlyErrors, validateNewPassword } from '../../utils/validators.js'

export default function ChangePasswordForm({ currentLabel = 'Current password' }) {
  const { changePassword } = useAuth()
  const form = useForm({
    initialValues: { currentPassword: '', newPassword: '', repeated: '' },
    validate: (v) =>
      onlyErrors({
        currentPassword: v.currentPassword ? null : 'Enter your current password',
        newPassword:
          validateNewPassword(v.newPassword) ??
          (v.newPassword === v.currentPassword ? 'Choose a different password' : null),
        repeated: v.repeated === v.newPassword ? null : 'The passwords do not match',
      }),
    onSubmit: async (v) => {
      await changePassword(v.currentPassword, v.newPassword)
      form.reset()
    },
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="space-y-5">
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField
        label={currentLabel}
        type="password"
        autoComplete="current-password"
        {...form.field('currentPassword')}
      />
      <TextField
        label="New password"
        type="password"
        autoComplete="new-password"
        hint="At least 10 characters"
        {...form.field('newPassword')}
      />
      <TextField
        label="Repeat new password"
        type="password"
        autoComplete="new-password"
        {...form.field('repeated')}
      />
      <FormActions form={form} label="Change password" />
    </form>
  )
}
