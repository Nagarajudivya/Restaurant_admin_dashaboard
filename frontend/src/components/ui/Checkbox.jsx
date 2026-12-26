/** Works with useForm: <Checkbox label="…" {...form.field('active')} /> */
export default function Checkbox({ label, hint, name, value, onChange }) {
  return (
    <label className="flex items-start gap-3">
      <input
        type="checkbox"
        name={name}
        checked={value}
        onChange={onChange}
        className="mt-1 size-4 accent-brand-600"
      />
      <span>
        <span className="block font-medium">{label}</span>
        {hint && <span className="text-sm text-ink-600">{hint}</span>}
      </span>
    </label>
  )
}
