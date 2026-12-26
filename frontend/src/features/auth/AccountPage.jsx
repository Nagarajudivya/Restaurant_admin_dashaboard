import { Link } from 'react-router'
import AppLayout from '../../components/layout/AppLayout.jsx'
import { useAuth } from '../../hooks/useAuth.js'
import ChangePasswordForm from './ChangePasswordForm.jsx'

export default function AccountPage() {
  const { user } = useAuth()
  return (
    <AppLayout>
      <section className="max-w-md space-y-6">
        {!user.mustChangePassword && (
          <Link to="/" className="text-sm font-medium text-brand-700 underline">
            Back to dashboard
          </Link>
        )}
        <div>
          <h1 className="text-3xl font-semibold">
            {user.mustChangePassword ? 'Choose your own password' : 'Your account'}
          </h1>
          <p className="mt-1 text-ink-600">
            {user.mustChangePassword
              ? 'You logged in with a temporary password. Replace it to continue.'
              : `${user.email}. Changing your password logs you out on other devices.`}
          </p>
        </div>
        <ChangePasswordForm
          currentLabel={user.mustChangePassword ? 'Temporary password' : 'Current password'}
        />
      </section>
    </AppLayout>
  )
}
