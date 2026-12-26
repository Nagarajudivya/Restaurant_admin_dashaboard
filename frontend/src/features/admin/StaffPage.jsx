import { useState } from 'react'
import { createStaff, listStaff, resetStaffPassword, setStaffActive } from '../../api/staffApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import StatusBadge from '../../components/ui/StatusBadge.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useForm } from '../../hooks/useForm.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { parseApiError } from '../../utils/apiError.js'
import { onlyErrors, validateEmail, validateName, validateNewPassword } from '../../utils/validators.js'

const passwordHint = 'At least 10 characters. They must choose their own at first login.'

export default function StaffPage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi((signal) => listStaff(restaurantId, signal), [restaurantId])
  return (
    <section className="space-y-8">
      <h1 className="text-3xl font-semibold">Staff</h1>
      <LoadState request={request}>
        {(staff) => (
          <ul className="divide-y divide-ink-200 panel">
            {staff.map((member) => (
              <StaffRow
                key={member.id}
                restaurantId={restaurantId}
                member={member}
                onChange={(updated) =>
                  request.setData((old) => old.map((m) => (m.id === updated.id ? updated : m)))
                }
              />
            ))}
          </ul>
        )}
      </LoadState>
      <AddStaffForm restaurantId={restaurantId} onAdded={request.reload} />
    </section>
  )
}

function StaffRow({ restaurantId, member, onChange }) {
  const [resetting, setResetting] = useState(false)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  async function toggle() {
    setBusy(true)
    setError(null)
    try {
      onChange(await setStaffActive(restaurantId, member.id, !member.active))
    } catch (e) {
      setError(parseApiError(e).message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <li className="space-y-4 px-5 py-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="min-w-0">
          <p className="font-medium">{member.fullName}</p>
          <p className="text-sm break-all text-ink-600">{member.email}</p>
        </div>
        {member.role === 'OWNER' ? (
          <span className="text-sm font-medium text-ink-600">Owner</span>
        ) : (
          <div className="flex flex-wrap items-center gap-3">
            <StatusBadge active={member.active} />
            <Button variant="secondary" onClick={() => setResetting((open) => !open)}>
              Reset password
            </Button>
            <Button variant="secondary" loading={busy} onClick={toggle}>
              {member.active ? 'Deactivate' : 'Activate'}
            </Button>
          </div>
        )}
      </div>
      {error && <Alert>{error}</Alert>}
      {resetting && <ResetPasswordForm restaurantId={restaurantId} member={member} />}
    </li>
  )
}

function ResetPasswordForm({ restaurantId, member }) {
  const form = useForm({
    initialValues: { temporaryPassword: '' },
    validate: (v) => onlyErrors({ temporaryPassword: validateNewPassword(v.temporaryPassword) }),
    onSubmit: (v) => resetStaffPassword(restaurantId, member.id, v.temporaryPassword),
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 max-w-md space-y-4">
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField
        label={`New temporary password for ${member.fullName}`}
        autoComplete="off"
        hint={passwordHint}
        {...form.field('temporaryPassword')}
      />
      <FormActions form={form} label="Set password" />
    </form>
  )
}

function AddStaffForm({ restaurantId, onAdded }) {
  const form = useForm({
    initialValues: { fullName: '', email: '', temporaryPassword: '' },
    validate: (v) =>
      onlyErrors({
        fullName: validateName(v.fullName, 'a name'),
        email: validateEmail(v.email),
        temporaryPassword: validateNewPassword(v.temporaryPassword),
      }),
    onSubmit: async (values) => {
      await createStaff(restaurantId, values)
      form.reset()
      onAdded()
    },
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 max-w-md space-y-5">
      <div>
        <h2 className="text-xl font-semibold">Add a staff member</h2>
        <p className="mt-1 text-sm text-ink-600">Staff can handle orders but cannot change the menu or settings.</p>
      </div>
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField label="Name" autoComplete="off" maxLength={120} {...form.field('fullName')} />
      <TextField label="Email" type="email" autoComplete="off" {...form.field('email')} />
      <TextField
        label="Temporary password"
        autoComplete="off"
        hint={passwordHint}
        {...form.field('temporaryPassword')}
      />
      <FormActions form={form} label="Add staff member" />
    </form>
  )
}
