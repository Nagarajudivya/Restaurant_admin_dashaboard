import { useId } from 'react'

/** as can be "input", "textarea" or "select"; options go in children. */
export default function TextField({ as: Control = 'input', label, error, hint, ...props }) {
  const id = useId()
  const note = error ?? hint
  return (
    <div>
      <label htmlFor={id} className="mb-1.5 block text-sm font-medium text-ink-700">
        {label}
      </label>
      <Control
        id={id}
        {...props}
        aria-invalid={Boolean(error)}
        aria-describedby={note ? `${id}-note` : undefined}
        className={`w-full rounded-xl border bg-white px-3 py-2.5 focus:outline-2 focus:outline-brand-600 ${error ? 'border-red-600' : 'border-ink-300'}`}
      />
      {note && (
        <p id={`${id}-note`} className={`mt-1.5 text-sm ${error ? 'text-red-700' : 'text-ink-600'}`}>
          {note}
        </p>
      )}
    </div>
  )
}
