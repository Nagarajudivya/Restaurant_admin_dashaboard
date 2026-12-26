import { useEffect, useState } from 'react'
import { Link, NavLink, useLocation } from 'react-router'
import { useAuth } from '../../hooks/useAuth.js'
import { parseApiError } from '../../utils/apiError.js'
import Alert from '../ui/Alert.jsx'
import Brand from '../ui/Brand.jsx'
import Button from '../ui/Button.jsx'
import Icon from '../ui/Icon.jsx'

/**
 * Frame shared by the restaurant dashboard and the platform pages. The menu is a column of icons on
 * wide screens. On smaller ones it is closed until the Menu button is pressed.
 */
export default function AppLayout({ links = [], switcher, children }) {
  const { user, logout } = useAuth()
  const { pathname } = useLocation()
  const [error, setError] = useState(null)
  const [menuOpen, setMenuOpen] = useState(false)

  useEffect(() => setMenuOpen(false), [pathname])
  useEffect(() => {
    if (!menuOpen) return
    const onKey = (e) => e.key === 'Escape' && setMenuOpen(false)
    document.addEventListener('keydown', onKey)
    return () => document.removeEventListener('keydown', onKey)
  }, [menuOpen])

  async function handleLogout() {
    try {
      await logout()
    } catch (e) {
      // The session is still open on the server, so do not pretend otherwise.
      setError(`You are still logged in. ${parseApiError(e).message}`)
      setMenuOpen(false)
    }
  }

  // On a wide screen "contents" lets the logo, bar and menu take their own places in the page grid.
  return (
    <div className="min-h-dvh lg:grid lg:grid-cols-[6.5rem_auto_1fr] lg:grid-rows-[auto_1fr] lg:gap-5 lg:p-5 print:block print:p-0">
      <header className="sticky top-0 z-30 bg-white shadow-sm lg:contents print:hidden">
        <div className="flex items-center justify-between px-4 py-3 lg:col-span-2 lg:px-2 lg:pr-6">
          <Brand />
          <Button
            variant="secondary"
            aria-expanded={menuOpen}
            aria-controls="app-menu"
            onClick={() => setMenuOpen(!menuOpen)}
            className="lg:hidden"
          >
            {menuOpen ? 'Close menu' : 'Menu'}
          </Button>
        </div>
        <div
          id="app-menu"
          className={`${menuOpen ? 'block' : 'hidden'} absolute inset-x-0 top-full max-h-[calc(100dvh-4rem)] space-y-5 overflow-y-auto rounded-b-3xl bg-white px-4 pt-1 pb-5 shadow-xl lg:contents lg:space-y-0`}
        >
          <div className="flex flex-wrap items-center gap-x-4 gap-y-3 lg:panel lg:rounded-full lg:py-2 lg:pr-2 lg:pl-6">
            {switcher}
            <div className="ml-auto flex items-center gap-3">
              <span
                aria-hidden="true"
                className="grid size-10 shrink-0 place-items-center rounded-full bg-brand-100 font-semibold text-brand-700"
              >
                {user.fullName.charAt(0)}
              </span>
              <Link to="/account" className="max-w-40 truncate text-sm font-medium hover:underline">
                {user.fullName}
              </Link>
              <Button variant="secondary" onClick={handleLogout}>
                Log out
              </Button>
            </div>
          </div>
          {links.length > 0 && <Navigation links={links} />}
        </div>
      </header>
      <main className="mx-auto w-full max-w-7xl min-w-0 space-y-6 px-4 py-6 lg:col-span-2 lg:p-0 lg:pb-6 print:max-w-none print:p-0">
        {error && <Alert>{error}</Alert>}
        {children}
      </main>
    </div>
  )
}

/** A narrow column of icons with their names. Neighbouring links with the same group share a card. */
function Navigation({ links }) {
  const groups = [...new Set(links.map((link) => link.group))]
  return (
    <nav
      aria-label="Main"
      className="space-y-4 lg:sticky lg:top-5 lg:max-h-[calc(100dvh-2.5rem)] lg:self-start lg:overflow-y-auto"
    >
      {groups.map((group) => (
        <ul key={group ?? ''} className="grid grid-cols-3 gap-2 lg:panel lg:grid-cols-1 lg:gap-0.5 lg:p-2">
          {links
            .filter((link) => link.group === group)
            .map(({ to, label, icon, end }) => (
              <li key={to}>
                <NavLink
                  to={to}
                  end={end}
                  className={({ isActive }) =>
                    `flex h-full flex-col items-center gap-1 rounded-2xl px-1 py-2 text-center text-xs leading-tight font-medium transition-colors focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-brand-600 ${isActive ? 'bg-night-900 text-white [&_svg]:text-brand-300' : 'text-ink-700 max-lg:bg-ink-50 hover:bg-brand-50 hover:text-brand-700'}`
                  }
                >
                  <Icon name={icon} className="size-5" />
                  {label}
                </NavLink>
              </li>
            ))}
        </ul>
      ))}
    </nav>
  )
}
