import { getRestaurant, updateRestaurant, uploadRestaurantImage } from '../../api/restaurantApi.js'
import Alert from '../../components/ui/Alert.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import ImageUpload from '../../components/ui/ImageUpload.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useAuth } from '../../hooks/useAuth.js'
import { useForm } from '../../hooks/useForm.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { onlyErrors, validateEmail, validateName } from '../../utils/validators.js'

export default function ProfilePage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi((signal) => getRestaurant(restaurantId, signal), [restaurantId])

  const upload = (kind) => async (image) =>
    request.setData(await uploadRestaurantImage(restaurantId, kind, image))

  return (
    <LoadState request={request}>
      {(restaurant) => (
        <section className="max-w-2xl space-y-8">
          <h1 className="text-3xl font-semibold">Restaurant profile</h1>
          <div className="flex flex-wrap gap-8">
            <ImageUpload label="Logo" url={restaurant.logoUrl} onUpload={upload('logo')} />
            <ImageUpload
              label="Cover photo"
              url={restaurant.coverUrl}
              onUpload={upload('cover')}
              className="h-32 w-64"
            />
          </div>
          <ProfileForm restaurant={restaurant} onSaved={request.setData} />
        </section>
      )}
    </LoadState>
  )
}

const fields = ['name', 'description', 'phone', 'email', 'addressLine', 'city', 'state', 'postalCode']

function ProfileForm({ restaurant, onSaved }) {
  const { reloadUser } = useAuth()
  const form = useForm({
    initialValues: Object.fromEntries(fields.map((name) => [name, restaurant[name] ?? ''])),
    validate: (v) =>
      onlyErrors({
        name: validateName(v.name, 'the restaurant name'),
        email: v.email.trim() ? validateEmail(v.email) : null,
      }),
    onSubmit: async (values) => {
      const saved = await updateRestaurant(restaurant.id, values)
      onSaved(saved)
      // The header shows the restaurant name, which comes from the user's memberships.
      if (saved.name !== restaurant.name) await reloadUser()
    },
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 space-y-5">
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField label="Name" maxLength={150} {...form.field('name')} />
      <TextField as="textarea" rows={3} label="Description" maxLength={1000} {...form.field('description')} />
      <div className="grid gap-5 sm:grid-cols-2">
        <TextField label="Phone" type="tel" maxLength={20} {...form.field('phone')} />
        <TextField label="Contact email" type="email" {...form.field('email')} />
      </div>
      <TextField label="Address" maxLength={255} {...form.field('addressLine')} />
      <div className="grid gap-5 sm:grid-cols-3">
        <TextField label="City" maxLength={100} {...form.field('city')} />
        <TextField label="State" maxLength={100} {...form.field('state')} />
        <TextField label="PIN code" maxLength={12} {...form.field('postalCode')} />
      </div>
      <FormActions form={form} />
    </form>
  )
}
