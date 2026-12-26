import { Link } from 'react-router'
import { listItems } from '../../api/menuApi.js'
import { listOrders } from '../../api/orderApi.js'
import { getPopularItems, getSummary } from '../../api/reportApi.js'
import { getRestaurant, getSettings, getWorkingHours } from '../../api/restaurantApi.js'
import { listTables } from '../../api/tableApi.js'
import breads from '../../assets/menu-ideas/breads.jpg'
import desserts from '../../assets/menu-ideas/desserts.jpg'
import drinks from '../../assets/menu-ideas/drinks.jpg'
import mainCourse from '../../assets/menu-ideas/main-course.jpg'
import rice from '../../assets/menu-ideas/rice.jpg'
import starters from '../../assets/menu-ideas/starters.jpg'
import photo from '../../assets/table.jpg'
import Alert from '../../components/ui/Alert.jsx'
import DishPhoto from '../../components/ui/DishPhoto.jsx'
import Figure from '../../components/ui/Figure.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import { useApi } from '../../hooks/useApi.js'
import { usePolling } from '../../hooks/usePolling.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { addDays, todayIn } from '../../utils/dates.js'
import { formatMoney } from '../../utils/money.js'
import { ACTIVE_STATUSES, statusLabels } from '../../utils/orderStatus.js'

export default function DashboardPage() {
  const { current } = useRestaurant()
  if (!current) return <p>Your account is not linked to a restaurant. Ask the owner to activate it.</p>
  return <Overview membership={current} />
}

function Overview({ membership }) {
  const isOwner = membership.role === 'OWNER'
  const request = useApi(
    (signal) => getRestaurant(membership.restaurantId, signal),
    [membership.restaurantId],
  )
  return (
    <LoadState request={request}>
      {(restaurant) => (
        <>
          {restaurant.status === 'INACTIVE' && (
            <p className="rounded-2xl border border-brand-200 bg-brand-50 px-5 py-4">
              The platform has deactivated this restaurant. Customers cannot place orders.
            </p>
          )}
          <Today restaurant={restaurant} isOwner={isOwner} />
        </>
      )}
    </LoadState>
  )
}

async function loadToday(restaurantId, isOwner, signal) {
  const newest = (status) =>
    listOrders(restaurantId, { status, size: 4 }, signal)
  const loadSales = async () => {
    const { currency, timezone } = await getSettings(restaurantId, signal)
    const today = todayIn(timezone)
    const [summary, popular] = await Promise.all([
      getSummary(restaurantId, { from: today, to: today }, signal),
      getPopularItems(restaurantId, { from: addDays(today, -6), to: today, limit: 6 }, signal),
    ])
    return { currency, summary, popular }
  }
  const [waiting, open, sales] = await Promise.all([
    newest(['NEW']),
    newest(ACTIVE_STATUSES),
    isOwner ? loadSales() : null, // staff may not see sales
  ])
  return { waiting: waiting.totalElements, open, sales }
}

/** The state of the restaurant right now. It refreshes itself. */
function Today({ restaurant, isOwner }) {
  const { id } = restaurant
  const request = usePolling((signal) => loadToday(id, isOwner, signal), [id, isOwner], { interval: 15_000 })
  // Only for the pictures, so the page also works when this request fails.
  const dishes = useApi(
    async (signal) => (isOwner ? (await listItems(id, { size: 100 }, signal)).content : []),
    [id, isOwner],
  )
  const { waiting, open, sales } = request.data ?? {}
  return (
    <div className="grid items-start gap-5 xl:grid-cols-[1fr_21rem]">
      {/* Two columns on a wide screen. On smaller ones today's numbers come right after the banner. */}
      <div className="min-w-0 space-y-5 max-xl:contents">
        <Hero restaurant={restaurant} waiting={waiting} />
        <div className="order-2 min-w-0 space-y-5">
          {isOwner && <SetupList restaurantId={id} />}
          {isOwner && dishes.data?.length === 0 && <MenuIdeas />}
          {isOwner && <CategoryTiles dishes={dishes.data ?? []} />}
          {sales && <Popular rows={sales.popular} dishes={dishes.data ?? []} />}
        </div>
      </div>
      <div className="order-1 min-w-0 space-y-5 md:max-xl:grid md:max-xl:grid-cols-2 md:max-xl:gap-5 md:max-xl:space-y-0">
        <LoadState request={request}>
          {() => (
            <>
              {request.stale && <Alert>These numbers may be out of date. {request.stale}</Alert>}
              <section>
                <h2 className="sr-only">Today</h2>
                <Numbers sales={sales} open={open.totalElements} waiting={waiting} />
              </section>
              <OpenOrders orders={open.content} />
            </>
          )}
        </LoadState>
      </div>
    </div>
  )
}

/** The restaurant's own cover photo, or a table of food until it has one. */
function Hero({ restaurant, waiting }) {
  return (
    <section className="relative isolate flex min-h-60 flex-col items-start justify-center overflow-hidden rounded-3xl bg-night-900 p-6 text-white sm:min-h-72 sm:p-9">
      <img
        src={restaurant.coverUrl ?? photo}
        alt=""
        className="absolute inset-y-0 right-0 -z-20 h-full w-full object-cover sm:w-2/3"
      />
      <div className="absolute inset-0 -z-10 bg-linear-to-r from-night-900 from-35% to-night-900/10 max-sm:from-10% max-sm:to-night-900/50" />
      <h1 className="max-w-md text-3xl font-semibold break-words sm:text-5xl">{restaurant.name}</h1>
      <p className="mt-3 max-w-xs text-night-100">
        {waiting > 0 ? 'Accept new orders quickly, so guests know the kitchen has seen them.' : 'New orders appear here as soon as a guest sends them.'}
      </p>
      <Link
        to="/admin/orders"
        className={`mt-6 rounded-full px-6 py-3 font-medium focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-white ${waiting > 0 ? 'bg-brand-600 text-white hover:bg-brand-700' : 'bg-white text-ink-900 hover:bg-brand-50'}`}
      >
        {!waiting ? 'See orders' : waiting === 1 ? '1 new order is waiting' : `${waiting} new orders are waiting`}
        <span aria-hidden="true"> →</span>
      </Link>
    </section>
  )
}

function Numbers({ sales, open, waiting }) {
  return (
    <dl className="grid grid-cols-2 gap-x-4 gap-y-7 rounded-3xl bg-linear-to-br from-brand-600 to-brand-700 p-6 text-white [&_dt]:text-white">
      {sales && (
        <div className="col-span-2">
          <dt className="text-sm">Sales today, with tax</dt>
          <dd className="mt-1 text-4xl font-semibold tracking-tight tabular-nums">
            {formatMoney(sales.summary.sales, sales.currency)}
          </dd>
        </div>
      )}
      <Figure label="Open orders" value={open} />
      {sales ? (
        <Figure label="Completed orders" value={sales.summary.completed} />
      ) : (
        <Figure label="New orders" value={waiting} />
      )}
    </dl>
  )
}

function OpenOrders({ orders }) {
  return (
    <section className="panel space-y-4 p-5">
      <h2 className="text-lg font-semibold">Latest open orders</h2>
      {orders.length === 0 ? (
        <p className="text-ink-600">No open orders right now.</p>
      ) : (
        <ul className="space-y-2">
          {orders.map((order) => (
            <li key={order.id} className="flex items-center justify-between gap-3 rounded-2xl bg-ink-50 px-4 py-3">
              <span className="min-w-0">
                <span className="block font-medium break-words">Table {order.tableNumber}</span>
                <span className="block text-sm text-ink-600">{statusLabels[order.status]}</span>
              </span>
              <span className="shrink-0 font-semibold text-brand-700 tabular-nums">
                {formatMoney(order.totalAmount, order.currency)}
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}

const ideas = [
  { name: 'Starters', picture: starters },
  { name: 'Main course', picture: mainCourse },
  { name: 'Rice', picture: rice },
  { name: 'Breads', picture: breads },
  { name: 'Desserts', picture: desserts },
  { name: 'Drinks', picture: drinks },
]

/** Food photos for a restaurant without dishes. Each one starts a category with that name. */
function MenuIdeas() {
  return (
    <section className="panel p-5">
      <SectionHeading title="Start your menu" to="/admin/categories" linkText="All categories" />
      <p className="mt-1 text-ink-600">Choose a category to add. Your own dishes will replace these example photos.</p>
      <ul className="mt-4 grid grid-cols-2 gap-3 md:grid-cols-3">
        {ideas.map(({ name, picture }) => (
          <li key={name}>
            <Link
              to={`/admin/categories?name=${encodeURIComponent(name)}`}
              className="group relative isolate flex h-36 items-end overflow-hidden rounded-2xl bg-night-900 p-4 text-white focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600 sm:h-48"
            >
              <img
                src={picture}
                alt=""
                className="absolute inset-0 -z-20 size-full object-cover transition-transform duration-300 group-hover:scale-105 motion-reduce:transition-none"
              />
              <span className="absolute inset-0 -z-10 bg-linear-to-t from-night-900 to-night-900/0 to-70%" />
              <span className="font-semibold sm:text-lg">{name}</span>
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}

const tileColors = ['bg-[#4d0f16]', 'bg-brand-600', 'bg-[#a81f08]', 'bg-night-800']

/** One tile per category, with a photo of one of its dishes. */
function CategoryTiles({ dishes }) {
  const categories = [...new Map(dishes.map((dish) => [dish.categoryId, dish.categoryName]))]
  if (categories.length === 0) return null
  return (
    <section className="panel p-5">
      <SectionHeading title="Your menu" to="/admin/items" linkText="All dishes" />
      <ul className="mt-4 grid grid-cols-2 gap-3 md:grid-cols-3">
        {categories.slice(0, 6).map(([id, name], index) => {
          const own = dishes.filter((dish) => dish.categoryId === id)
          const picture = own.find((dish) => dish.imageUrl)?.imageUrl
          return (
            <li key={id}>
              <Link
                to={`/admin/items?category=${id}`}
                className={`relative isolate flex h-32 flex-col overflow-hidden rounded-2xl p-4 text-white focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600 ${tileColors[index % tileColors.length]}`}
              >
                <span className="line-clamp-2 leading-tight font-semibold break-words sm:text-lg">{name}</span>{' '}
                <span className="mt-auto text-sm">
                  {own.length} {own.length === 1 ? 'dish' : 'dishes'}
                </span>
                <DishPhoto
                  src={picture}
                  className="absolute -right-5 -bottom-5 -z-10 size-20 rounded-full ring-4 ring-white/20 sm:-right-6 sm:-bottom-6 sm:size-28"
                />
              </Link>
            </li>
          )
        })}
      </ul>
    </section>
  )
}

function Popular({ rows, dishes }) {
  const pictures = new Map(dishes.map((dish) => [dish.id, dish.imageUrl]))
  return (
    <section>
      <SectionHeading title="Most ordered in the last 7 days" to="/admin/reports" linkText="All reports" />
      {rows.length === 0 ? (
        <p className="mt-2 text-ink-600">Dishes appear here after your first completed order.</p>
      ) : (
        <ol className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {rows.map((dish) => (
            <li key={dish.menuItemId} className="panel flex min-h-28 items-stretch overflow-hidden">
              <div className="flex min-w-0 flex-1 flex-col justify-between gap-2 p-4">
                <span className="leading-snug font-medium break-words">{dish.name}</span>
                <span className="font-semibold text-brand-700 tabular-nums">{dish.quantity} sold</span>
              </div>
              <DishPhoto src={pictures.get(dish.menuItemId)} className="w-28 shrink-0 rounded-l-[2.5rem]" />
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}

function SectionHeading({ title, to, linkText }) {
  return (
    <div className="flex items-center justify-between gap-4">
      <h2 className="text-lg font-semibold">{title}</h2>
      <Link
        to={to}
        className="shrink-0 rounded-full border border-brand-200 bg-brand-50 px-4 py-1.5 text-sm font-medium text-brand-700 hover:bg-brand-100"
      >
        {linkText}
      </Link>
    </div>
  )
}

/** Tells the owner what still stops customers from ordering. */
function SetupList({ restaurantId }) {
  const request = useApi(
    async (signal) => {
      const [hours, items, tables, settings] = await Promise.all([
        getWorkingHours(restaurantId, signal),
        listItems(restaurantId, { size: 1 }, signal),
        listTables(restaurantId, signal),
        getSettings(restaurantId, signal),
      ])
      const usable = tables.filter((table) => table.active)
      return [
        hours.length === 0 && { to: '/admin/hours', text: 'Set your opening hours. Until then you count as closed.' },
        items.totalElements === 0 && { to: '/admin/items', text: 'Add dishes to your menu.' },
        usable.length === 0 && { to: '/admin/tables', text: 'Add your tables.' },
        usable.some((table) => table.qrStatus !== 'ACTIVE') && {
          to: '/admin/qr',
          text: 'Create or activate the missing QR codes.',
        },
        !settings.acceptingOrders && { to: '/admin/settings', text: 'Switch on “Accept orders”.' },
      ].filter(Boolean)
    },
    [restaurantId],
  )
  return (
    <div>
      <LoadState request={request}>
        {(steps) =>
          steps.length === 0 ? (
            <p className="px-1 text-sm text-ink-700">Setup is complete. Customers can order during your opening hours.</p>
          ) : (
            <div className="rounded-3xl border border-brand-200 bg-brand-50 p-5">
              <h2 className="text-xl font-semibold">Before customers can order</h2>
              <ul className="mt-2 list-disc space-y-1 pl-5">
                {steps.map(({ to, text }) => (
                  <li key={to}>
                    <Link to={to} className="text-brand-700 underline">
                      {text}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          )
        }
      </LoadState>
    </div>
  )
}
