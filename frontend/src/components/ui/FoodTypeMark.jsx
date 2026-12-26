const types = {
  VEG: { label: 'Vegetarian', color: 'border-green-700', shape: 'rounded-full bg-green-700' },
  EGG: { label: 'Contains egg', color: 'border-amber-600', shape: 'rounded-full bg-amber-600' },
  NON_VEG: {
    label: 'Non-vegetarian',
    color: 'border-red-800',
    shape: 'bg-red-800 [clip-path:polygon(50%_0,100%_100%,0_100%)]',
  },
}

/** The square symbol used on Indian food labels. */
export default function FoodTypeMark({ type }) {
  const { label, color, shape } = types[type]
  return (
    <span
      role="img"
      aria-label={label}
      title={label}
      className={`inline-grid size-4 shrink-0 place-items-center border-2 bg-white ${color}`}
    >
      <span className={`size-2 ${shape}`} />
    </span>
  )
}
