import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { deleteItem, listCategories, listItems, setItemAvailable } from '../../api/menuApi.js'
import { getSettings } from '../../api/restaurantApi.js'
import Button from '../../components/ui/Button.jsx'
import ConfirmButton from '../../components/ui/ConfirmButton.jsx'
import DishPhoto from '../../components/ui/DishPhoto.jsx'
import FoodTypeMark from '../../components/ui/FoodTypeMark.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import SearchList from '../../components/ui/SearchList.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { useSearchList } from '../../hooks/useSearchList.js'
import { formatMoney } from '../../utils/money.js'

export default function ItemsPage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi(
    async (signal) => {
      const [categories, settings] = await Promise.all([
        listCategories(restaurantId, signal),
        getSettings(restaurantId, signal),
      ])
      return { categories, currency: settings.currency }
    },
    [restaurantId],
  )
  return (
    <section className="space-y-6">
      <LoadState request={request}>
        {({ categories, currency }) =>
          categories.length === 0 ? (
            <div className="space-y-3">
              <h1 className="text-3xl font-semibold">Menu items</h1>
              <p>Every item belongs to a category, so start by adding one, such as Starters.</p>
              <Link to="/admin/categories" className="font-medium text-brand-700 underline">
                Add a category
              </Link>
            </div>
          ) : (
            <ItemList restaurantId={restaurantId} categories={categories} currency={currency} />
          )
        }
      </LoadState>
    </section>
  )
}

function ItemList({ restaurantId, categories, currency }) {
  const [params] = useSearchParams() // the overview links here with ?category=3
  const [categoryId, setCategoryId] = useState(params.get('category') ?? '')
  const list = useSearchList(
    (params, signal) => listItems(restaurantId, params, signal),
    categoryId ? { categoryId } : {},
  )
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="text-3xl font-semibold">Menu items</h1>
        <Link
          to="/admin/items/new"
          className="rounded-full bg-brand-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-brand-700"
        >
          Add item
        </Link>
      </div>
      <SearchList
        list={list}
        searchLabel="Search items"
        emptyText="No items found."
        filters={
          <TextField
            as="select"
            label="Category"
            value={categoryId}
            onChange={(e) => {
              setCategoryId(e.target.value)
              list.setPage(0)
            }}
          >
            <option value="">All categories</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </TextField>
        }
        renderRow={(item) => (
          <>
            <div className="flex min-w-0 items-center gap-4">
              <DishPhoto src={item.imageUrl} className="size-16 shrink-0 rounded-2xl" />
              <div className="min-w-0">
                <p className="flex items-center gap-2 font-medium">
                  <FoodTypeMark type={item.foodType} />
                  <span className="break-words">{item.name}</span>
                </p>
                <p className="text-sm text-ink-600">
                  {item.categoryName}, {formatMoney(item.price, currency)}
                </p>
                {!item.available && <p className="text-sm font-medium text-red-700">Sold out</p>}
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-3">
              <Button
                variant="secondary"
                loading={list.busyId === item.id}
                onClick={() =>
                  list.updateRow(item.id, () => setItemAvailable(restaurantId, item.id, !item.available))
                }
              >
                {item.available ? 'Mark sold out' : 'Mark available'}
              </Button>
              <Link
                to={`/admin/items/${item.id}`}
                aria-label={`Edit ${item.name}`}
                className="rounded-full border border-ink-300 bg-white px-4 py-2.5 text-sm font-semibold hover:border-brand-600 hover:bg-brand-50"
              >
                Edit
              </Link>
              <ConfirmButton
                label="Delete"
                question={`Delete ${item.name}?`}
                loading={list.busyId === item.id}
                onConfirm={() => list.removeRow(item.id, () => deleteItem(restaurantId, item.id))}
              />
            </div>
          </>
        )}
      />
    </>
  )
}
