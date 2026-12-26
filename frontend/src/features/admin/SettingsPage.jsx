import { getSettings, updateSettings } from '../../api/restaurantApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Checkbox from '../../components/ui/Checkbox.jsx'
import FormActions from '../../components/ui/FormActions.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useForm } from '../../hooks/useForm.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { onlyErrors } from '../../utils/validators.js'

export default function SettingsPage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi((signal) => getSettings(restaurantId, signal), [restaurantId])
  return (
    <LoadState request={request}>
      {(settings) => <SettingsForm restaurantId={restaurantId} settings={settings} />}
    </LoadState>
  )
}

const withCurrent = (options, current) => (options.includes(current) ? options : [current, ...options])
const timezones = Intl.supportedValuesOf('timeZone')

function SettingsForm({ restaurantId, settings }) {
  const form = useForm({
    initialValues: { ...settings, taxPercent: String(settings.taxPercent) },
    validate: (v) =>
      onlyErrors({
        taxPercent:
          /^\d{1,3}(\.\d{1,2})?$/.test(v.taxPercent.trim()) && Number(v.taxPercent) <= 100
            ? null
            : 'Enter a number from 0 to 100, with at most two decimals',
      }),
    onSubmit: (v) => updateSettings(restaurantId, { ...v, taxPercent: Number(v.taxPercent) }),
  })

  return (
    <section className="max-w-2xl space-y-6">
      <h1 className="text-3xl font-semibold">Settings</h1>
      <form onSubmit={form.handleSubmit} noValidate className="panel p-5 sm:p-7 space-y-5">
        {form.formError && <Alert>{form.formError}</Alert>}
        <Checkbox
          label="Accept orders"
          hint="Turn off when the kitchen is too busy. Customers can still read the menu."
          {...form.field('acceptingOrders')}
        />
        <TextField
          label="Tax (%)"
          inputMode="decimal"
          hint="Added on top of menu prices"
          {...form.field('taxPercent')}
        />
        <TextField as="select" label="Currency" {...form.field('currency')}>
          {withCurrent(['INR', 'USD', 'EUR', 'GBP', 'AED', 'SGD'], settings.currency).map((c) => (
            <option key={c}>{c}</option>
          ))}
        </TextField>
        <TextField
          as="select"
          label="Timezone"
          hint="Used for opening hours and daily reports"
          {...form.field('timezone')}
        >
          {withCurrent(timezones, settings.timezone).map((zone) => (
            <option key={zone}>{zone}</option>
          ))}
        </TextField>
        <FormActions form={form} />
      </form>
    </section>
  )
}
