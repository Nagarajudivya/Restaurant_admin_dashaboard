import { api } from './axiosClient.js'

const report = (name) => (restaurantId, params, signal) =>
  api.get(`/restaurants/${restaurantId}/reports/${name}`, { params, signal }).then((r) => r.data)

export const getSummary = report('summary')
export const getDailySales = report('daily')
export const getMonthlySales = report('monthly')
export const getPopularItems = report('popular-items')
export const getCategorySales = report('categories')
