import { useCart } from '../../hooks/useCart.js'
import { MAX_QUANTITY } from './cart.js'

/** An Add button that turns into − 2 + once the dish is in the cart. Both have the same size, so nothing moves. */
export default function QuantityControl({ item }) {
  const { quantityOf, setQuantity } = useCart()
  const quantity = quantityOf(item.id)
  const box = 'inline-flex h-11 w-28 shrink-0 items-center rounded-full text-base font-semibold'
  const press = 'rounded-full focus-visible:outline-2'

  if (quantity === 0) {
    return (
      <button
        type="button"
        aria-label={`Add ${item.name}`}
        onClick={() => setQuantity(item, 1)}
        className={`${box} ${press} justify-center bg-brand-600 text-white hover:bg-brand-700 focus-visible:outline-offset-2 focus-visible:outline-brand-600`}
      >
        Add
      </button>
    )
  }
  return (
    <div role="group" aria-label={`Quantity of ${item.name}`} className={`${box} bg-night-900 text-white`}>
      <button
        type="button"
        aria-label={`One less ${item.name}`}
        onClick={() => setQuantity(item, quantity - 1)}
        className={`${press} h-full w-10 hover:bg-white/15 focus-visible:outline-brand-300`}
      >
        −
      </button>
      <span aria-live="polite" className="flex-1 text-center tabular-nums">
        {quantity}
      </span>
      <button
        type="button"
        aria-label={`One more ${item.name}`}
        disabled={quantity >= MAX_QUANTITY}
        onClick={() => setQuantity(item, quantity + 1)}
        className={`${press} h-full w-10 hover:bg-white/15 focus-visible:outline-brand-300 disabled:opacity-40`}
      >
        +
      </button>
    </div>
  )
}
