import Button from './Button.jsx'

export default function FormActions({ form, label = 'Save changes' }) {
  return (
    <div className="flex items-center gap-4">
      <Button type="submit" loading={form.submitting}>
        {label}
      </Button>
      <span role="status" className="text-sm font-medium text-brand-700">
        {form.saved && 'Saved'}
      </span>
    </div>
  )
}
