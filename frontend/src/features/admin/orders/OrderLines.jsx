import { formatMoney } from '../../../utils/money.js'

/** The dishes and notes of an order. */
export default function OrderLines({ order }) {
  return (
    <>
      <ul className="space-y-1.5">
        {order.items.map((item, index) => (
          <li key={index} className="flex justify-between gap-3">
            <span className="min-w-0 break-words">
              <strong>{item.quantity} ×</strong> {item.name}
              {item.specialInstructions && (
                <span className="block font-medium text-brand-700">{item.specialInstructions}</span>
              )}
            </span>
            <span className="shrink-0 text-ink-600">{formatMoney(item.lineTotal, order.currency)}</span>
          </li>
        ))}
      </ul>
      {order.specialInstructions && (
        <p className="rounded-xl bg-brand-50 px-3 py-2 font-medium break-words text-brand-900">
          {order.specialInstructions}
        </p>
      )}
      <p className="flex justify-between border-t-2 border-dashed border-ink-200 pt-2 font-semibold">
        <span>Total{order.taxAmount > 0 && ' with tax'}</span>
        <span>{formatMoney(order.totalAmount, order.currency)}</span>
      </p>
    </>
  )
}
