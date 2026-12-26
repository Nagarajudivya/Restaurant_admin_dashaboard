/** One number with its label. Use inside a <dl>. */
export default function Figure({ label, value }) {
  return (
    <div>
      <dt className="text-sm text-ink-600">{label}</dt>
      <dd className="font-display text-3xl font-semibold tabular-nums">{value}</dd>
    </div>
  )
}
