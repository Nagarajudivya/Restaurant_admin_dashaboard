const reasons = {
  RESTAURANT_INACTIVE: 'This restaurant is not taking orders here.',
  TABLE_INACTIVE: 'Ordering is switched off for this table. Please ask the staff.',
  NOT_ACCEPTING_ORDERS: 'The kitchen is not taking orders right now. Please ask the staff.',
  CLOSED: 'The restaurant is closed right now. You can still read the menu.',
}

/** Explains why ordering is off. Shows nothing while it is on. */
export default function OrderingNotice({ reason }) {
  if (!reason) return null
  return (
    <p className="mt-4 rounded-xl border border-brand-200 bg-brand-50 px-4 py-3 text-ink-900">{reasons[reason]}</p>
  )
}
