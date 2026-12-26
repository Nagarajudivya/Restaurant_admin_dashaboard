export default function StatusBadge({ active }) {
  return (
    <span
      className={`inline-block rounded-md px-2 py-0.5 text-sm font-medium ${active ? 'bg-brand-100 text-ink-900' : 'bg-ink-200 text-ink-700'}`}
    >
      {active ? 'Active' : 'Inactive'}
    </span>
  )
}
