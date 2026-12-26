import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { createCategory, deleteCategory, listCategories, updateCategory } from '../../api/menuApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import Checkbox from '../../components/ui/Checkbox.jsx'
import ConfirmButton from '../../components/ui/ConfirmButton.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useForm } from '../../hooks/useForm.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { parseApiError } from '../../utils/apiError.js'
import { onlyErrors, validateOrder } from '../../utils/validators.js'

export default function CategoriesPage() {
  const { restaurantId } = useRestaurant().current
  const [params] = useSearchParams()
  const suggested = params.get('name') ?? '' // from the ideas on the overview
  const request = useApi((signal) => listCategories(restaurantId, signal), [restaurantId])
  return (
    <section className="max-w-3xl space-y-8">
      <div>
        <h1 className="text-3xl font-semibold">Categories</h1>
        <p className="mt-1 text-ink-600">Sections of your menu, such as Starters or Drinks.</p>
      </div>
      <LoadState request={request}>
        {(categories) => (
          <>
            {categories.length > 0 && (
              <ul className="divide-y divide-ink-200 panel">
                {categories.map((category) => (
                  <CategoryRow
                    key={category.id}
                    restaurantId={restaurantId}
                    category={category}
                    onChanged={request.reload}
                  />
                ))}
              </ul>
            )}
            <div className="max-w-md space-y-5">
              <h2 className="text-xl font-semibold">Add a category</h2>
              {/* The key gives an empty form with the next position after each new category. */}
              <CategoryForm
                key={categories.length}
                category={{
                  name: categories.some((c) => c.name === suggested) ? '' : suggested,
                  description: '',
                  displayOrder: Math.max(0, ...categories.map((c) => c.displayOrder)) + 1,
                  active: true,
                }}
                submitLabel="Add category"
                onSubmit={async (values) => {
                  await createCategory(restaurantId, values)
                  request.reload()
                }}
              />
            </div>
          </>
        )}
      </LoadState>
    </section>
  )
}

function CategoryRow({ restaurantId, category, onChanged }) {
  const [editing, setEditing] = useState(false)
  const [status, setStatus] = useState({ busy: false, error: null })

  async function handleDelete() {
    setStatus({ busy: true, error: null })
    try {
      await deleteCategory(restaurantId, category.id)
      onChanged()
    } catch (e) {
      setStatus({ busy: false, error: parseApiError(e).message })
    }
  }

  return (
    <li className="space-y-4 px-5 py-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="min-w-0">
          <p className="font-medium break-words">
            {category.name}
            {!category.active && <span className="font-normal text-ink-600"> (hidden)</span>}
          </p>
          <p className="text-sm text-ink-600">
            {category.itemCount} {category.itemCount === 1 ? 'item' : 'items'}
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <Button
            variant="secondary"
            aria-label={`${editing ? 'Close' : 'Edit'} ${category.name}`}
            onClick={() => setEditing((open) => !open)}
          >
            {editing ? 'Close' : 'Edit'}
          </Button>
          <ConfirmButton
            label="Delete"
            question={`Delete ${category.name}?`}
            loading={status.busy}
            onConfirm={handleDelete}
          />
        </div>
      </div>
      {status.error && <Alert>{status.error}</Alert>}
      {editing && (
        <CategoryForm
          category={category}
          submitLabel="Save changes"
          onSubmit={async (values) => {
            await updateCategory(restaurantId, category.id, values)
            setEditing(false)
            onChanged()
          }}
        />
      )}
    </li>
  )
}

function CategoryForm({ category, submitLabel, onSubmit }) {
  const form = useForm({
    initialValues: {
      name: category.name,
      description: category.description ?? '',
      displayOrder: String(category.displayOrder),
      active: category.active,
    },
    validate: (v) =>
      onlyErrors({
        name: v.name.trim() ? null : 'Enter a name',
        displayOrder: validateOrder(v.displayOrder),
      }),
    onSubmit: (v) => onSubmit({ ...v, displayOrder: Number(v.displayOrder) }),
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 max-w-md space-y-5">
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField label="Name" maxLength={100} {...form.field('name')} />
      <TextField as="textarea" rows={2} label="Description (optional)" maxLength={500} {...form.field('description')} />
      <TextField label="Position" inputMode="numeric" hint="Lower numbers come first" {...form.field('displayOrder')} />
      <Checkbox
        label="Show to customers"
        hint="Hiding a category also hides its items."
        {...form.field('active')}
      />
      <FormActions form={form} label={submitLabel} />
    </form>
  )
}
