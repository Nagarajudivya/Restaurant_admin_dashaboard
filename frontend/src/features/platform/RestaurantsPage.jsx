import { getStatistics, listRestaurants, setRestaurantStatus } from '../../api/platformApi.js'
import Button from '../../components/ui/Button.jsx'
import Figure from '../../components/ui/Figure.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import StatusBadge from '../../components/ui/StatusBadge.jsx'
import { useApi } from '../../hooks/useApi.js'
import SearchList from '../../components/ui/SearchList.jsx'
import { useSearchList } from '../../hooks/useSearchList.js'

export default function RestaurantsPage() {
  const list = useSearchList(listRestaurants)
  const statistics = useApi(getStatistics, [])

  async function toggle(restaurant) {
    const status = restaurant.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
    await list.updateRow(restaurant.id, () => setRestaurantStatus(restaurant.id, status))
    statistics.reload()
  }

  return (
    <section className="space-y-8">
      <h1 className="text-3xl font-semibold">Restaurants</h1>
      <LoadState request={statistics}>
        {(s) => (
          <dl className="grid grid-cols-2 gap-x-8 gap-y-5 sm:flex sm:gap-12">
            <Figure label="Restaurants" value={s.restaurants} />
            <Figure label="Active" value={s.activeRestaurants} />
            <Figure label="Users" value={s.users} />
            <Figure label="Orders today" value={s.ordersToday} />
          </dl>
        )}
      </LoadState>
      <SearchList
        list={list}
        searchLabel="Search by restaurant name"
        emptyText="No restaurants found."
        renderRow={(restaurant) => (
          <>
            <div className="min-w-0">
              <p className="font-medium">{restaurant.name}</p>
              <p className="text-sm break-all text-ink-600">{restaurant.ownerEmail}</p>
              <p className="text-sm text-ink-600">
                {restaurant.ordersLast30Days} orders in the last 30 days
                {restaurant.lastOrderAt &&
                  `, last on ${new Date(restaurant.lastOrderAt).toLocaleDateString()}`}
              </p>
            </div>
            <div className="flex items-center gap-3">
              <StatusBadge active={restaurant.status === 'ACTIVE'} />
              <Button
                variant="secondary"
                loading={list.busyId === restaurant.id}
                onClick={() => toggle(restaurant)}
              >
                {restaurant.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
              </Button>
            </div>
          </>
        )}
      />
    </section>
  )
}
