import Icon from './Icon.jsx'

/** A dish photo, or a calm placeholder of the same size. */
export default function DishPhoto({ src, className = '' }) {
  if (src) return <img src={src} alt="" loading="lazy" className={`object-cover ${className}`} />
  return (
    <span className={`grid place-items-center bg-linear-to-br from-brand-50 to-brand-200 text-brand-600 ${className}`}>
      <Icon name="items" className="size-2/5 max-h-14 max-w-14" />
    </span>
  )
}
