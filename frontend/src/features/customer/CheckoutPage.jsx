import { useState } from 'react'
import { useNavigate, useOutletContext } from 'react-router'
import { placeOrder } from '../../api/publicApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import PageLoader from '../../components/ui/PageLoader.jsx'
import TextField from '../../components/ui/TextField.jsx'
import { useCart } from '../../hooks/useCart.js'
import { useForm } from '../../hooks/useForm.js'
import { formatMoney } from '../../utils/money.js'
import { onlyErrors, validateOptionalPhone } from '../../utils/validators.js'
import OrderingNotice from './OrderingNotice.jsx'
import { rememberOrder } from './recentOrders.js'
import SubPage from './SubPage.jsx'
import Totals from './Totals.jsx'

const orNull = (text) => text.trim() || null

export default function CheckoutPage() {
  const { restaurant, table, token, menuPath, canOrder, unavailableReason, reload } = useOutletContext()
  const { currency, taxPercent } = restaurant
  const cart = useCart()
  const navigate = useNavigate()
  const [placed, setPlaced] = useState(false)
  const [unsure, setUnsure] = useState(false)

  const form = useForm({
    initialValues: { customerName: '', customerPhone: '', specialInstructions: '' },
    validate: (values) => onlyErrors({ customerPhone: validateOptionalPhone(values.customerPhone) }),
    onSubmit: async (values) => {
      setUnsure(false)
      const expectedTotal = cart.totals.total
      try {
        const order = await placeOrder(
          {
            qrToken: token,
            customerName: orNull(values.customerName),
            customerPhone: orNull(values.customerPhone),
            specialInstructions: orNull(values.specialInstructions),
            expectedTotal, // only compared by the server, which calculates the real total
            items: cart.lines.map((line) => ({
              menuItemId: line.itemId,
              quantity: line.quantity,
              specialInstructions: orNull(line.note),
            })),
          },
          cart.orderKey(),
        )
        rememberOrder(token, order)
        setPlaced(true)
        cart.clear()
        // An earlier attempt may have arrived even though its answer got lost.
        const differs = order.totalAmount !== expectedTotal
        navigate(`/orders/${order.publicId}`, { replace: true, state: { menuPath, differs } })
      } catch (error) {
        const status = error.response?.status
        if (!status || status >= 500) setUnsure(true)
        else if (status === 409 || status === 410) reload() // shows the new prices and availability
        throw error
      }
    },
  })

  if (placed) return <PageLoader />
  if (cart.lines.length === 0) {
    return (
      <SubPage title="Your order" backTo={menuPath} backLabel="Back to the menu">
        <p className="mt-4 text-ink-700">Your cart is empty.</p>
      </SubPage>
    )
  }
  return (
    <SubPage title="Your order" backTo={`${menuPath}/cart`} backLabel="Change the cart">
      <p className="text-ink-700">
        {restaurant.name}, table {table.tableNumber}
      </p>
      <OrderingNotice reason={unavailableReason} />
      <div className="ticket mt-4 p-5">
        <ul className="space-y-2">
          {cart.lines.map((line) => (
            <li key={line.itemId} className="flex justify-between gap-4">
              <span className="min-w-0 break-words">
                {line.quantity} × {line.item?.name ?? line.name}
                {line.note.trim() && <span className="block text-sm text-ink-600">{line.note}</span>}
              </span>
              {line.orderable ? (
                <span>{formatMoney(line.item.price * line.quantity, currency)}</span>
              ) : (
                <span className="shrink-0 font-semibold text-red-800">Not available</span>
              )}
            </li>
          ))}
        </ul>
        <Totals {...cart.totals} taxPercent={taxPercent} currency={currency} />
      </div>

      <form onSubmit={form.handleSubmit} noValidate className="mt-6 space-y-4">
        <TextField label="Your name (optional)" autoComplete="given-name" maxLength={100} {...form.field('customerName')} />
        <TextField
          label="Phone number (optional)"
          type="tel"
          autoComplete="tel"
          maxLength={20}
          {...form.field('customerPhone')}
        />
        <TextField
          as="textarea"
          rows={2}
          label="Note for the kitchen (optional)"
          maxLength={500}
          {...form.field('specialInstructions')}
        />
        {form.formError && <Alert>{form.formError}</Alert>}
        {unsure && (
          <p className="text-ink-700">
            Your order may or may not have arrived. Press the button again: it will not be ordered twice.
          </p>
        )}
        <Button
          type="submit"
          loading={form.submitting}
          disabled={!canOrder || cart.hasUnavailable}
          className="w-full py-3 text-base"
        >
          Place order, {formatMoney(cart.totals.total, currency)}
        </Button>
        <p className="text-center text-sm text-ink-600">You pay at the restaurant.</p>
      </form>
    </SubPage>
  )
}
