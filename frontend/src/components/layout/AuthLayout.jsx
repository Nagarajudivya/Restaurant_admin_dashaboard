import photo from '../../assets/table.jpg'
import Brand from '../ui/Brand.jsx'

export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <div className="grid min-h-dvh place-items-center sm:p-6">
      <div className="panel grid w-full max-w-5xl max-sm:min-h-dvh max-sm:content-start max-sm:rounded-none sm:p-3 lg:min-h-[40rem] lg:grid-cols-2">
        <aside className="relative isolate flex min-h-52 flex-col justify-between overflow-hidden bg-night-900 p-6 text-white max-sm:rounded-b-[2rem] sm:rounded-2xl lg:p-9">
          <img src={photo} alt="" className="absolute inset-0 -z-20 size-full object-cover" />
          <div className="absolute inset-0 -z-10 bg-linear-to-t from-night-900 via-night-900/35 to-night-900/70" />
          <Brand />
          <div>
            <p className="max-w-sm text-2xl leading-tight font-semibold sm:text-4xl">Dinner starts with a scan.</p>
            <p className="mt-3 hidden max-w-sm text-night-100 lg:block">
              Guests order from their own phone. The kitchen sees it within seconds.
            </p>
          </div>
        </aside>
        <main className="grid place-items-center px-6 py-10 lg:px-12">
          <div className="w-full max-w-md">
            <h1 className="text-3xl font-semibold">{title}</h1>
            <p className="mt-2 mb-7 text-ink-600">{subtitle}</p>
            {children}
            <p className="mt-6 text-ink-600">{footer}</p>
          </div>
        </main>
      </div>
    </div>
  )
}
