/**
 * Keeps the items that match every word of the query and the food type ('ALL' for any).
 * Categories left without items are removed.
 */
export function filterMenu(categories, query, foodType) {
  const words = query.toLowerCase().split(/\s+/).filter(Boolean)
  const matches = (item) => {
    const text = `${item.name} ${item.description ?? ''}`.toLowerCase()
    return (foodType === 'ALL' || item.foodType === foodType) && words.every((word) => text.includes(word))
  }
  return categories
    .map((category) => ({ ...category, items: category.items.filter(matches) }))
    .filter((category) => category.items.length > 0)
}
