import { useContext } from 'react'
import { RestaurantContext } from '../context/RestaurantContext.jsx'

export function useRestaurant() {
  const value = useContext(RestaurantContext)
  if (!value) throw new Error('useRestaurant must be used inside RestaurantProvider')
  return value
}
