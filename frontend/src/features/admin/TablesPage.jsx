import { useState } from 'react'
import { Link } from 'react-router'
import { createTable, deleteTable, listTables, updateTable } from '../../api/tableApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import Checkbox from '../../components/ui/Checkbox.jsx'
import ConfirmButton from '../../components/ui/ConfirmButton.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import StatusBadge from '../../components/ui/StatusBadge.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useForm } from '../../hooks/useForm.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { parseApiError } from '../../utils/apiError.js'
import { sortByTable } from '../../utils/sortTables.js'
import { onlyErrors } from '../../utils/validators.js'

export default function TablesPage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi((signal) => listTables(restaurantId, signal), [restaurantId])
  return (
    <section className="max-w-3xl space-y-8">
      <div>
        <h1 className="text-3xl font-semibold">Tables</h1>
        <p className="mt-1 text-ink-600">
          Create a code for each table on the{' '}
          <Link to="/admin/qr" className="font-medium text-brand-700 underline">
            QR codes
          </Link>{' '}
          page.
        </p>
      </div>
      <LoadState request={request}>
        {(tables) =>
          tables.length > 0 && (
            <ul className="divide-y divide-ink-200 panel">
              {sortByTable(tables).map((table) => (
                <TableRow
                  key={table.id}
                  restaurantId={restaurantId}
                  table={table}
                  onChanged={request.reload}
                />
              ))}
            </ul>
          )
        }
      </LoadState>
      <div className="space-y-5">
        <h2 className="text-xl font-semibold">Add a table</h2>
        <TableForm
          table={{ tableNumber: '', capacity: 4, active: true }}
          submitLabel="Add table"
          clearAfterSave
          onSubmit={async (values) => {
            await createTable(restaurantId, values)
            request.reload()
          }}
        />
      </div>
    </section>
  )
}

function TableRow({ restaurantId, table, onChanged }) {
  const [editing, setEditing] = useState(false)
  const [status, setStatus] = useState({ busy: false, error: null })

  async function handleDelete() {
    setStatus({ busy: true, error: null })
    try {
      await deleteTable(restaurantId, table.id)
      onChanged()
    } catch (e) {
      setStatus({ busy: false, error: parseApiError(e).message })
    }
  }

  return (
    <li className="space-y-4 px-5 py-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="min-w-0">
          <p className="font-medium break-words">{table.tableNumber}</p>
          {table.capacity && (
            <p className="text-sm text-ink-600">
              {table.capacity} {table.capacity === 1 ? 'seat' : 'seats'}
            </p>
          )}
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <StatusBadge active={table.active} />
          <Button
            variant="secondary"
            aria-label={`${editing ? 'Close' : 'Edit'} ${table.tableNumber}`}
            onClick={() => setEditing((open) => !open)}
          >
            {editing ? 'Close' : 'Edit'}
          </Button>
          <ConfirmButton
            label="Delete"
            question={`Delete ${table.tableNumber}?`}
            loading={status.busy}
            onConfirm={handleDelete}
          />
        </div>
      </div>
      {status.error && <Alert>{status.error}</Alert>}
      {editing && (
        <TableForm
          table={table}
          submitLabel="Save changes"
          onSubmit={async (values) => {
            await updateTable(restaurantId, table.id, values)
            setEditing(false)
            onChanged()
          }}
        />
      )}
    </li>
  )
}

const validCapacity = (value) =>
  value === '' || (/^\d{1,3}$/.test(value) && Number(value) >= 1 && Number(value) <= 100)

function TableForm({ table, submitLabel, clearAfterSave = false, onSubmit }) {
  const form = useForm({
    initialValues: {
      tableNumber: table.tableNumber,
      capacity: String(table.capacity ?? ''),
      active: table.active,
    },
    validate: (v) =>
      onlyErrors({
        tableNumber: v.tableNumber.trim() ? null : 'Enter a table number or name',
        capacity: validCapacity(v.capacity.trim()) ? null : 'Enter a number from 1 to 100, or leave empty',
      }),
    onSubmit: async (v) => {
      const seats = v.capacity.trim()
      await onSubmit({ ...v, capacity: seats === '' ? null : Number(seats) })
      if (clearAfterSave) form.reset()
    },
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 max-w-md space-y-5">
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField
        label="Table number or name"
        maxLength={20}
        hint="For example T1 or Patio 3"
        {...form.field('tableNumber')}
      />
      <TextField label="Seats (optional)" inputMode="numeric" {...form.field('capacity')} />
      <Checkbox
        label="Active"
        hint="Customers cannot order from an inactive table."
        {...form.field('active')}
      />
      <FormActions form={form} label={submitLabel} />
    </form>
  )
}
