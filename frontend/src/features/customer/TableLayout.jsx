import { useEffect } from 'react'
import { Outlet, useParams } from 'react-router'
import { getPublicMenu, resolveQr } from '../../api/publicApi.js'
import LoadState from '../../components/ui/LoadState.jsx'
import { CartProvider } from '../../context/CartContext.jsx'
import { useApi } from '../../hooks/useApi.js'

/**
 * Loads the restaurant, table and menu once and shares them with the menu, cart and checkout.
 * The token identifies the table; the slug only makes the address readable.
 */
export default function TableLayout() {
  const { slug, token } = useParams()
  // Both requests start together, which is faster on a slow phone than one after the other.
  const request = useApi((signal) => Promise.all([resolveQr(token, signal), getPublicMenu(token, signal)]), [token])
  useReloadOnReturn(request.reload)
  return (
    <main className="mx-auto min-h-dvh max-w-2xl px-4 pt-4 pb-28">
      <LoadState request={request}>
        {([context, { categories }]) => (
          <CartProvider key={token} token={token} categories={categories} taxPercent={context.restaurant.taxPercent}>
            <Outlet
              context={{
                ...context,
                categories,
                token,
                menuPath: `/r/${slug}/t/${token}`,
                reload: request.reload,
              }}
            />
          </CartProvider>
        )}
      </LoadState>
    </main>
  )
}

/** Phones often come back to a menu opened long ago, when prices or sold-out dishes have changed. */
function useReloadOnReturn(reload) {
  useEffect(() => {
    let hiddenAt = null
    const onChange = () => {
      if (document.hidden) hiddenAt = Date.now()
      else if (hiddenAt && Date.now() - hiddenAt > 60_000) reload()
    }
    document.addEventListener('visibilitychange', onChange)
    return () => document.removeEventListener('visibilitychange', onChange)
  }, [reload])
}
