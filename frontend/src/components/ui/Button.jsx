const variants = {
  primary: 'focus-visible:outline-brand-600 bg-brand-600 text-white hover:bg-brand-700',
  secondary: 'focus-visible:outline-brand-600 border border-ink-300 bg-white text-ink-800 hover:border-brand-600 hover:bg-brand-50',
  onDark: 'border border-white/35 text-white hover:bg-white/10 focus-visible:outline-brand-300',
  danger: 'focus-visible:outline-brand-600 bg-red-700 text-white hover:bg-red-800',
}

// Letters in this typeface sit high in their line, so the top padding is a little larger.
export default function Button({ variant = 'primary', loading = false, className = '', children, ...props }) {
  return (
    <button
      type="button"
      {...props}
      disabled={loading || props.disabled}
      className={`rounded-full px-5 py-2.5 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 disabled:cursor-not-allowed disabled:opacity-60 ${variants[variant]} ${className}`}
    >
      {loading ? 'Please wait…' : children}
    </button>
  )
}
