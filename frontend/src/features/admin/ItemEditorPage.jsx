import { Link, useNavigate, useParams } from 'react-router'
import { createItem, getItem, listCategories, updateItem, uploadItemImage } from '../../api/menuApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Checkbox from '../../components/ui/Checkbox.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import ImageUpload from '../../components/ui/ImageUpload.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useForm } from '../../hooks/useForm.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { onlyErrors, validateOrder, validatePrice } from '../../utils/validators.js'

/** Adds a new item, or edits the one whose ID is in the address. */
export default function ItemEditorPage() {
  const { restaurantId } = useRestaurant().current
  const { itemId } = useParams()
  const navigate = useNavigate()
  const request = useApi(
    async (signal) => {
      const [categories, item] = await Promise.all([
        listCategories(restaurantId, signal),
        itemId ? getItem(restaurantId, itemId, signal) : null,
      ])
      return { categories, item }
    },
    [restaurantId, itemId],
  )
  const setItem = (item) => request.setData((old) => ({ ...old, item }))

  async function handleSubmit(values) {
    if (itemId) {
      setItem(await updateItem(restaurantId, itemId, values))
    } else {
      // A photo needs an item to belong to, so it is added on the edit page that opens next.
      const created = await createItem(restaurantId, values)
      navigate(`/admin/items/${created.id}`, { replace: true })
    }
  }

  return (
    <section className="max-w-2xl space-y-6">
      <Link to="/admin/items" className="text-sm font-medium text-brand-700 underline">
        Back to menu items
      </Link>
      <LoadState request={request}>
        {({ categories, item }) => (
          <>
            <h1 className="text-3xl font-semibold break-words">{item ? item.name : 'Add item'}</h1>
            {item && (
              <ImageUpload
                label="Photo"
                url={item.imageUrl}
                onUpload={async (image) => setItem(await uploadItemImage(restaurantId, itemId, image))}
                className="h-40 w-56"
              />
            )}
            {categories.length === 0 ? (
              <p>
                Add a <Link to="/admin/categories" className="text-brand-700 underline">category</Link>{' '}
                first.
              </p>
            ) : (
              <ItemForm item={item} categories={categories} onSubmit={handleSubmit} />
            )}
          </>
        )}
      </LoadState>
    </section>
  )
}

function ItemForm({ item, categories, onSubmit }) {
  const form = useForm({
    initialValues: {
      name: item?.name ?? '',
      description: item?.description ?? '',
      price: item ? item.price.toFixed(2) : '',
      categoryId: String(item?.categoryId ?? categories[0].id),
      foodType: item?.foodType ?? 'VEG',
      displayOrder: String(item?.displayOrder ?? 0),
      available: item?.available ?? true,
    },
    validate: (v) =>
      onlyErrors({
        name: v.name.trim() ? null : 'Enter a name',
        price: validatePrice(v.price),
        displayOrder: validateOrder(v.displayOrder),
      }),
    onSubmit: (v) =>
      onSubmit({
        ...v,
        price: Number(v.price),
        categoryId: Number(v.categoryId),
        displayOrder: Number(v.displayOrder),
      }),
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 space-y-5">
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField label="Name" maxLength={150} {...form.field('name')} />
      <TextField as="textarea" rows={3} label="Description (optional)" maxLength={1000} {...form.field('description')} />
      <div className="grid gap-5 sm:grid-cols-2">
        <TextField label="Price" inputMode="decimal" hint="Without tax" {...form.field('price')} />
        <TextField as="select" label="Category" {...form.field('categoryId')}>
          {categories.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name}
            </option>
          ))}
        </TextField>
        <TextField as="select" label="Food type" {...form.field('foodType')}>
          <option value="VEG">Vegetarian</option>
          <option value="NON_VEG">Non-vegetarian</option>
          <option value="EGG">Contains egg</option>
        </TextField>
        <TextField
          label="Position"
          inputMode="numeric"
          hint="Lower numbers come first"
          {...form.field('displayOrder')}
        />
      </div>
      <Checkbox label="Available" hint="Turn off when it is sold out." {...form.field('available')} />
      <FormActions form={form} label={item ? 'Save changes' : 'Add item'} />
    </form>
  )
}
