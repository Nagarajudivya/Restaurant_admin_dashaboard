import { useEffect, useMemo, useRef, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router'
import Button from '../../components/ui/Button.jsx'
import DishPhoto from '../../components/ui/DishPhoto.jsx'
import FoodTypeMark from '../../components/ui/FoodTypeMark.jsx'
import { filterMenu } from './filterMenu.js'
import ItemDetails from './ItemDetails.jsx'
import MenuItemCard from './MenuItemCard.jsx'

const foodTypes = { VEG: 'Veg', EGG: 'Egg', NON_VEG: 'Non-veg' }

/** The menu with search, a food type filter and shortcuts to each category. */
export default function MenuBrowser({ categories, currency, canOrder }) {
  const [query, setQuery] = useState('')
  const [foodType, setFoodType] = useState('ALL')
  const listRef = useRef(null)
  const { selected, openItem, closeItem } = useSelectedItem(categories)

  const visible = useMemo(() => filterMenu(categories, query, foodType), [categories, query, foodType])
  const typesOnMenu = Object.keys(foodTypes).filter((type) =>
    categories.some((category) => category.items.some((item) => item.foodType === type)),
  )

  /** Results get shorter while typing, so return to their start if the customer had scrolled down. */
  const search = (text) => {
    setQuery(text)
    if (listRef.current.getBoundingClientRect().top < 0) listRef.current.scrollIntoView()
  }

  const goTo = (id) => {
    const heading = document.getElementById(`category-${id}`)
    heading.scrollIntoView()
    heading.focus({ preventScroll: true }) // keyboard and screen reader users continue from here
  }

  return (
    <>
      {typesOnMenu.length > 1 && (
        <div role="group" aria-label="Food type" className="mt-3 flex flex-wrap gap-2">
          {['ALL', ...typesOnMenu].map((type) => (
            <Chip key={type} aria-pressed={foodType === type} onClick={() => setFoodType(type)}>
              {type !== 'ALL' && (
                <span aria-hidden="true" className="inline-flex">
                  <FoodTypeMark type={type} />
                </span>
              )}
              {foodTypes[type] ?? 'All'}
            </Chip>
          ))}
        </div>
      )}

      <div className="sticky top-0 z-20 -mx-4 mt-1 bg-ink-50/60 px-4 pt-2 pb-1 backdrop-blur-xl">
        {/* 16px text: iPhones zoom the page when an input's text is smaller. */}
        <input
          type="search"
          aria-label="Search the menu"
          placeholder="Search the menu"
          value={query}
          onChange={(e) => search(e.target.value)}
          className="mb-2 w-full rounded-full border border-ink-300 bg-white px-5 py-2.5 text-base placeholder:text-ink-500 focus-visible:outline-2 focus-visible:outline-brand-600"
        />
        {visible.length > 1 && (
          <CategoryTabs categories={visible} onSelect={goTo} />
        )}
      </div>

      <div ref={listRef} className="scroll-mt-28">
        {visible.map((category) => (
          <section key={category.id} aria-labelledby={`category-${category.id}`} className="pt-5">
            <h2
              id={`category-${category.id}`}
              tabIndex={-1}
              className="scroll-mt-34 text-2xl font-semibold break-words outline-none"
            >
              {category.name}
            </h2>
            <ul className="mt-3 space-y-3">
              {category.items.map((item) => (
                <MenuItemCard
                  key={item.id}
                  item={item}
                  currency={currency}
                  canOrder={canOrder}
                  onOpen={() => openItem(item.id)}
                />
              ))}
            </ul>
          </section>
        ))}
        {visible.length === 0 && (
          <div role="status" className="space-y-3 pt-8">
            <p className="text-ink-700">No dishes match your search.</p>
            <Button
              variant="secondary"
              onClick={() => {
                setQuery('')
                setFoodType('ALL')
              }}
            >
              Show the full menu
            </Button>
          </div>
        )}
      </div>

      {selected && <ItemDetails item={selected} currency={currency} canOrder={canOrder} onClose={closeItem} />}
    </>
  )
}

/**
 * Keeps the open dish in the address (?item=21), so the phone's Back button closes the dish
 * instead of leaving the menu.
 */
function useSelectedItem(categories) {
  const [params, setParams] = useSearchParams()
  const location = useLocation()
  const navigate = useNavigate()
  const id = Number(params.get('item'))
  const selected = categories.flatMap((category) => category.items).find((item) => item.id === id)

  const openItem = (itemId) => setParams({ item: itemId }, { state: { fromMenu: true } })
  const closeItem = () => {
    if (location.state?.fromMenu) navigate(-1)
    else setParams({}, { replace: true }) // opened from a link, so there is no menu to go back to
  }
  return { selected, openItem, closeItem }
}

/** Shortcuts to the categories. The one being read is marked and kept in view. */
function CategoryTabs({ categories, onSelect }) {
  const navRef = useRef(null)
  const current = useCategoryInView(categories)

  useEffect(() => {
    const nav = navRef.current
    const tab = nav.querySelector('[aria-current]')
    // Moves only this row. scrollIntoView() would also move the page under the customer's finger.
    if (tab) nav.scrollLeft = tab.offsetLeft - (nav.clientWidth - tab.offsetWidth) / 2
  }, [current])

  return (
    <nav ref={navRef} aria-label="Categories" className="relative -mx-4 flex gap-2 overflow-x-auto px-4 pb-1.5 [scrollbar-width:none]">
      {categories.map((category) => (
        <button
          key={category.id}
          type="button"
          aria-current={category.id === current || undefined}
          onClick={() => onSelect(category.id)}
          className="flex min-h-11 shrink-0 items-center gap-2 rounded-full bg-white py-1 pr-4 pl-1.5 text-sm font-medium whitespace-nowrap text-ink-700 hover:text-ink-900 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-brand-600 aria-[current]:bg-brand-600 aria-[current]:text-white"
        >
          <DishPhoto
            src={category.items.find((item) => item.imageUrl)?.imageUrl}
            className="size-8 shrink-0 rounded-full"
          />
          {category.name}
        </button>
      ))}
    </nav>
  )
}

/** The ID of the last category whose heading has reached the sticky bar. */
function useCategoryInView(categories) {
  const [current, setCurrent] = useState(categories[0].id)
  useEffect(() => {
    const update = () => {
      const atEnd = window.scrollY > 0 && window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - 2
      const reached = categories.filter(
        ({ id }) => atEnd || document.getElementById(`category-${id}`).getBoundingClientRect().top < 170,
      )
      setCurrent((reached.at(-1) ?? categories[0]).id)
    }
    update()
    window.addEventListener('scroll', update, { passive: true })
    return () => window.removeEventListener('scroll', update)
  }, [categories])
  return current
}

function Chip({ children, ...props }) {
  return (
    <button
      type="button"
      {...props}
      className="inline-flex min-h-10 shrink-0 items-center gap-1.5 rounded-full border border-ink-300 bg-white px-3 text-sm font-medium whitespace-nowrap hover:bg-ink-100 focus-visible:outline-2 focus-visible:outline-brand-600 aria-pressed:border-night-900 aria-pressed:bg-night-900 aria-pressed:text-white"
    >
      {children}
    </button>
  )
}
