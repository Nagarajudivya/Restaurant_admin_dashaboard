import { useNavigate, useOutletContext } from 'react-router'
import Button from '../../components/ui/Button.jsx'
import { useCart } from '../../hooks/useCart.js'
import { formatMoney } from '../../utils/money.js'
import OrderingNotice from './OrderingNotice.jsx'
import QuantityControl from './QuantityControl.jsx'
import SubPage from './SubPage.jsx'
import Totals from './Totals.jsx'

export default function CartPage() {
  const { restaurant, menuPath, canOrder, unavailableReason } = useOutletContext()
  const { currency, taxPercent } = restaurant
  const { lines, totals, hasUnavailable, setQuantity, setNote } = useCart()
  const navigate = useNavigate()

  return (
    <SubPage title="Your cart" backTo={menuPath} backLabel="Back to the menu">
      <OrderingNotice reason={unavailableReason} />
      {lines.length === 0 ? (
        <p className="mt-4 text-ink-700">Your cart is empty.</p>
      ) : (
        <>
          <ul className="mt-4 space-y-3">
            {lines.map((line) => (
              <li key={line.itemId} className="rounded-3xl bg-white p-4 shadow-[0_1px_2px_rgb(60_30_10/0.1)]">
                <div className="flex items-start justify-between gap-4">
                  <div className="min-w-0">
                    <h2 className="text-xl font-semibold break-words">{line.item?.name ?? line.name}</h2>
                    {line.orderable ? (
                      <p className="text-ink-700">{formatMoney(line.item.price, currency)}</p>
                    ) : (
                      <p className="font-semibold text-red-800">{line.item ? 'Sold out' : 'No longer on the menu'}</p>
                    )}
                  </div>
                  {line.orderable ? (
                    <QuantityControl item={line.item} />
                  ) : (
                    <Button
                      variant="secondary"
                      aria-label={`Remove ${line.name}`}
                      onClick={() => setQuantity({ id: line.itemId }, 0)}
                    >
                      Remove
                    </Button>
                  )}
                </div>
                {line.orderable && (
                  <input
                    aria-label={`Note for ${line.item.name}`}
                    placeholder="Add a note, for example: no onion"
                    maxLength={300}
                    value={line.note}
                    onChange={(e) => setNote(line.itemId, e.target.value)}
                    className="mt-3 w-full rounded-xl border border-ink-300 bg-white px-3 py-2 text-base placeholder:text-ink-500 focus-visible:outline-2 focus-visible:outline-brand-600"
                  />
                )}
              </li>
            ))}
          </ul>
          <Totals {...totals} taxPercent={taxPercent} currency={currency} />
          {hasUnavailable && (
            <p className="mt-4 font-medium text-red-800">Remove the dishes that are not available to continue.</p>
          )}
          <Button
            className="mt-6 w-full py-3 text-base"
            disabled={!canOrder || hasUnavailable}
            onClick={() => navigate(`${menuPath}/checkout`)}
          >
            Continue
          </Button>
        </>
      )}
    </SubPage>
  )
}
