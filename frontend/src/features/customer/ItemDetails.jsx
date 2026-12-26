import { useEffect, useRef } from 'react'
import Button from '../../components/ui/Button.jsx'
import FoodTypeMark from '../../components/ui/FoodTypeMark.jsx'
import { formatMoney } from '../../utils/money.js'
import QuantityControl from './QuantityControl.jsx'

/** The browser's own <dialog> keeps keyboard focus inside and closes with Escape. */
export default function ItemDetails({ item, currency, canOrder, onClose }) {
  const ref = useRef(null)
  useEffect(() => {
    if (!ref.current.open) ref.current.showModal()
  }, [])
  const close = () => ref.current.close() // raises the close event, which calls onClose

  return (
    <dialog
      ref={ref}
      aria-labelledby="item-name"
      onClose={onClose}
      onClick={(e) => e.target === e.currentTarget && close()} // a tap on the dark area
      className="mx-auto mt-auto mb-0 max-h-[90dvh] w-full max-w-lg overflow-y-auto rounded-t-3xl bg-white text-ink-900 backdrop:bg-black/60 sm:mb-auto sm:rounded-2xl"
    >
      <div>
        {item.imageUrl && (
          <img src={item.imageUrl} alt="" className="h-64 w-full object-cover sm:h-80" />
        )}
        <div className="p-5">
          <FoodTypeMark type={item.foodType} />
          <h2 id="item-name" className="mt-1 text-3xl font-semibold break-words">
            {item.name}
          </h2>
          <p className="mt-1 text-xl font-semibold text-brand-700 tabular-nums">{formatMoney(item.price, currency)}</p>
          {!item.available && <p className="mt-1 font-semibold text-red-800">Sold out</p>}
          {item.description && (
            <p className="mt-3 break-words whitespace-pre-line text-ink-700">{item.description}</p>
          )}
          <div className="mt-6 flex items-center justify-between gap-4">
            <Button variant="secondary" onClick={close}>
              Close
            </Button>
            {canOrder && item.available && <QuantityControl item={item} />}
          </div>
        </div>
      </div>
    </dialog>
  )
}
