import { useNavigate } from 'react-router'
import { createRestaurant } from '../../api/restaurantApi.js'
import Alert from '../../components/ui/Alert.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useAuth } from '../../hooks/useAuth.js'
import { useForm } from '../../hooks/useForm.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { onlyErrors, validateName } from '../../utils/validators.js'

export default function NewRestaurantPage() {
  const { reloadUser } = useAuth()
  const { select } = useRestaurant()
  const navigate = useNavigate()
  const form = useForm({
    initialValues: { name: '' },
    validate: (v) => onlyErrors({ name: validateName(v.name, 'the restaurant name') }),
    onSubmit: async (values) => {
      const created = await createRestaurant(values)
      await reloadUser()
      select(created.id)
      navigate('/admin/profile')
    },
  })
  return (
    <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 max-w-md space-y-5">
      <h1 className="text-3xl font-semibold">Add another restaurant</h1>
      {form.formError && <Alert>{form.formError}</Alert>}
      <TextField label="Restaurant name" maxLength={150} {...form.field('name')} />
      <FormActions form={form} label="Add restaurant" />
    </form>
  )
}
