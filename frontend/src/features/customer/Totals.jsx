import { formatMoney } from '../../utils/money.js'

export default function Totals({ subtotal, taxPercent, tax, total, currency }) {
  return (
    <dl className="mt-5 space-y-1 border-t-2 border-dashed border-ink-300 pt-4">
      {taxPercent > 0 && (
        <>
          <Row label="Dishes" amount={formatMoney(subtotal, currency)} />
          <Row label={`Tax (${taxPercent}%)`} amount={formatMoney(tax, currency)} />
        </>
      )}
      <Row label="Total" amount={formatMoney(total, currency)} strong />
    </dl>
  )
}

function Row({ label, amount, strong }) {
  return (
    <div className={`flex justify-between ${strong ? 'font-display text-2xl font-semibold' : 'text-ink-700'}`}>
      <dt>{label}</dt>
      <dd>{amount}</dd>
    </div>
  )
}
