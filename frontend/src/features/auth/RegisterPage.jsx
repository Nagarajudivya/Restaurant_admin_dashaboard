import { Link } from 'react-router'
import AuthLayout from '../../components/layout/AuthLayout.jsx'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useAuth } from '../../hooks/useAuth.js'
import { useForm } from '../../hooks/useForm.js'
import { onlyErrors, validateEmail, validateName, validateNewPassword } from '../../utils/validators.js'

export default function RegisterPage() {
  const { register } = useAuth()
  const form = useForm({
    initialValues: { fullName: '', restaurantName: '', email: '', password: '' },
    validate: (v) =>
      onlyErrors({
        fullName: validateName(v.fullName, 'your name'),
        restaurantName: validateName(v.restaurantName, 'the restaurant name'),
        email: validateEmail(v.email),
        password: validateNewPassword(v.password),
      }),
    onSubmit: register,
  })

  return (
    <AuthLayout
      title="Register your restaurant"
      subtitle="You will be the owner and can add staff later."
      footer={
        <>
          Already registered?{' '}
          <Link to="/login" className="font-medium text-brand-700 underline">
            Log in
          </Link>
        </>
      }
    >
      <form onSubmit={form.handleSubmit} noValidate className="space-y-5">
        {form.formError && <Alert>{form.formError}</Alert>}
        <TextField label="Your name" autoComplete="name" maxLength={120} {...form.field('fullName')} />
        <TextField
          label="Restaurant name"
          autoComplete="organization"
          maxLength={150}
          {...form.field('restaurantName')}
        />
        <TextField label="Email" type="email" autoComplete="email" {...form.field('email')} />
        <TextField
          label="Password"
          type="password"
          autoComplete="new-password"
          hint="At least 10 characters"
          {...form.field('password')}
        />
        <Button type="submit" loading={form.submitting} className="w-full">
          Create account
        </Button>
      </form>
    </AuthLayout>
  )
}
