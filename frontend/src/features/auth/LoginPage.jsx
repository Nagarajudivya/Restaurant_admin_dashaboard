import { Link } from 'react-router'
import AuthLayout from '../../components/layout/AuthLayout.jsx'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useAuth } from '../../hooks/useAuth.js'
import { useForm } from '../../hooks/useForm.js'
import { onlyErrors, validateEmail } from '../../utils/validators.js'

export default function LoginPage() {
  const { login } = useAuth()
  // On success the user changes and GuestRoute redirects, so no navigation is needed here.
  const form = useForm({
    initialValues: { email: '', password: '' },
    validate: (v) =>
      onlyErrors({
        email: validateEmail(v.email),
        password: v.password ? null : 'Enter your password',
      }),
    onSubmit: login,
  })

  return (
    <AuthLayout
      title="Log in"
      subtitle="Manage your restaurant's menu, tables and orders."
      footer={
        <>
          New here?{' '}
          <Link to="/register" className="font-medium text-brand-700 underline">
            Register your restaurant
          </Link>
        </>
      }
    >
      <form onSubmit={form.handleSubmit} noValidate className="space-y-5">
        {form.formError && <Alert>{form.formError}</Alert>}
        <TextField label="Email" type="email" autoComplete="email" {...form.field('email')} />
        <TextField
          label="Password"
          type="password"
          autoComplete="current-password"
          {...form.field('password')}
        />
        <Button type="submit" loading={form.submitting} className="w-full">
          Log in
        </Button>
      </form>
    </AuthLayout>
  )
}
