import { useState } from 'react'
import { getWorkingHours, saveWorkingHours } from '../../api/restaurantApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { parseApiError } from '../../utils/apiError.js'

const days = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday']

export default function HoursPage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi((signal) => getWorkingHours(restaurantId, signal), [restaurantId])
  return (
    <LoadState request={request}>
      {(hours) => <HoursForm restaurantId={restaurantId} hours={hours} />}
    </LoadState>
  )
}

let nextKey = 0
const withKey = (period) => ({ ...period, key: (nextKey += 1) })

function HoursForm({ restaurantId, hours }) {
  const [periods, setPeriods] = useState(() => hours.map(withKey))
  const [status, setStatus] = useState({ saving: false, saved: false, error: null })

  const change = (update) => {
    setPeriods(update)
    setStatus({ saving: false, saved: false, error: null })
  }
  const add = (dayOfWeek) =>
    change((old) => [...old, withKey({ dayOfWeek, opensAt: '11:00', closesAt: '23:00' })])
  const edit = (key, values) =>
    change((old) => old.map((p) => (p.key === key ? { ...p, ...values } : p)))
  const remove = (key) => change((old) => old.filter((p) => p.key !== key))
  const copyMonday = () =>
    change((old) => {
      const monday = old.filter((p) => p.dayOfWeek === 1)
      return days.flatMap((_, i) => monday.map((p) => withKey({ ...p, dayOfWeek: i + 1 })))
    })

  async function handleSubmit(event) {
    event.preventDefault()
    if (periods.some((p) => !p.opensAt || !p.closesAt)) {
      setStatus({ saving: false, saved: false, error: 'Fill in every opening and closing time' })
      return
    }
    setStatus({ saving: true, saved: false, error: null })
    try {
      await saveWorkingHours(
        restaurantId,
        periods.map(({ dayOfWeek, opensAt, closesAt }) => ({ dayOfWeek, opensAt, closesAt })),
      )
      setStatus({ saving: false, saved: true, error: null })
    } catch (e) {
      const { message, fields } = parseApiError(e)
      setStatus({ saving: false, saved: false, error: fields.hours ?? message })
    }
  }

  return (
    <form onSubmit={handleSubmit} className="panel p-5 sm:p-7 max-w-3xl space-y-6">
      <div>
        <h1 className="text-3xl font-semibold">Opening hours</h1>
        <p className="mt-1 text-ink-600">
          Customers can order only during these hours. If you close after midnight, enter that time on
          the day you opened, for example 18:00 to 02:00.
        </p>
      </div>
      {status.error && <Alert>{status.error}</Alert>}
      <ul className="divide-y divide-ink-200 panel">
        {days.map((day, index) => {
          const dayPeriods = periods.filter((p) => p.dayOfWeek === index + 1)
          return (
            <li key={day} className="grid gap-3 px-5 py-4 sm:grid-cols-[8rem_1fr_auto] sm:items-start">
              <h2 className="py-2 font-medium">{day}</h2>
              <div className="space-y-2">
                {dayPeriods.length === 0 && <p className="py-2 text-ink-500">Closed</p>}
                {dayPeriods.map((p) => (
                  <div key={p.key} className="flex flex-wrap items-center gap-2">
                    <TimeInput
                      label={`${day} opens at`}
                      value={p.opensAt}
                      onChange={(opensAt) => edit(p.key, { opensAt })}
                    />
                    <span>to</span>
                    <TimeInput
                      label={`${day} closes at`}
                      value={p.closesAt}
                      onChange={(closesAt) => edit(p.key, { closesAt })}
                    />
                    <button
                      type="button"
                      aria-label={`Remove ${day} ${p.opensAt} to ${p.closesAt}`}
                      onClick={() => remove(p.key)}
                      className="px-2 py-2 text-sm text-red-700 underline"
                    >
                      Remove
                    </button>
                  </div>
                ))}
              </div>
              <div className="flex gap-4 py-2 text-sm font-medium text-brand-700">
                {index === 0 && dayPeriods.length > 0 && (
                  <button type="button" onClick={copyMonday} className="underline">
                    Copy to all days
                  </button>
                )}
                <button
                  type="button"
                  aria-label={`Add hours on ${day}`}
                  onClick={() => add(index + 1)}
                  className="underline"
                >
                  Add hours
                </button>
              </div>
            </li>
          )
        })}
      </ul>
      <div className="flex items-center gap-4">
        <Button type="submit" loading={status.saving}>
          Save hours
        </Button>
        <span role="status" className="text-sm font-medium text-brand-700">
          {status.saved && 'Saved'}
        </span>
      </div>
    </form>
  )
}

function TimeInput({ label, value, onChange }) {
  return (
    <input
      type="time"
      aria-label={label}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      className="rounded-xl border border-ink-300 bg-white px-2 py-1.5"
    />
  )
}
