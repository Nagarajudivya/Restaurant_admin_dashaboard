/** formatMoney(1240.5, 'INR') gives ₹1,240.50 */
export const formatMoney = (amount, currency) =>
  new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount)
