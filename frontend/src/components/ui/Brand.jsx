/** The corner square of a QR code, which is also the shape of the veg mark on Indian food labels. */
export default function Brand({ className = '' }) {
  return (
    <span className={`inline-flex items-center gap-2.5 text-lg font-semibold whitespace-nowrap ${className}`}>
      <span aria-hidden="true" className="grid size-8 place-items-center rounded-xl border-4 border-brand-500">
        <span className="size-3 rounded-full bg-brand-500" />
      </span>
      Restaurant QR
    </span>
  )
}
