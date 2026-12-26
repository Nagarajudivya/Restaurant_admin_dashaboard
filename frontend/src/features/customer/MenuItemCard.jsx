import FoodTypeMark from '../../components/ui/FoodTypeMark.jsx'
import { formatMoney } from '../../utils/money.js'
import QuantityControl from './QuantityControl.jsx'

/** The z-10 on the quantity keeps it above the layer that opens the dish. */
export default function MenuItemCard({ item, currency, canOrder, onOpen }) {
  return (
    <li className="panel relative flex gap-3 p-3">
      <div className="min-w-0 flex-1 py-1 pl-1">
        <FoodTypeMark type={item.foodType} />
        <h3 className="mt-1.5 text-lg leading-tight font-semibold break-words">
          {/* The ::after layer covers the whole card, so a tap anywhere opens the dish. */}
          <button
            type="button"
            onClick={onOpen}
            className="cursor-pointer text-left after:absolute after:inset-0 focus-visible:outline-none focus-visible:after:outline-2 focus-visible:after:outline-brand-600"
          >
            {item.name}
          </button>
        </h3>
        <p className="mt-1 font-semibold text-brand-700 tabular-nums">{formatMoney(item.price, currency)}</p>
        {item.description && (
          <p className="mt-1 line-clamp-2 text-sm break-words text-ink-600">{item.description}</p>
        )}
        {!item.available && <p className="mt-1 text-sm font-semibold text-red-800">Sold out</p>}
      </div>
      <div className={`flex w-32 shrink-0 flex-col items-center ${item.imageUrl ? '' : 'justify-center'}`}>
        {item.imageUrl && (
          <img
            src={item.imageUrl}
            alt=""
            loading="lazy"
            className={`h-28 w-32 rounded-2xl object-cover ${item.available ? '' : 'opacity-50 grayscale'}`}
          />
        )}
        {canOrder && item.available && (
          <div className={`relative z-10 ${item.imageUrl ? '-mt-6' : ''}`}>
            <QuantityControl item={item} />
          </div>
        )}
      </div>
    </li>
  )
}
