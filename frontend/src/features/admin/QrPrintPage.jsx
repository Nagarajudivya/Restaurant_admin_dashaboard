import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { getQrImage, listQrCodes } from '../../api/qrApi.js'
import Button from '../../components/ui/Button.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { sortByTable } from '../../utils/sortTables.js'

/** Cards ready for printing. ?code=5 prints one code; without it, all active codes are shown. */
export default function QrPrintPage() {
  const { restaurantId, restaurantName } = useRestaurant().current
  const only = Number(useSearchParams()[0].get('code'))
  const request = useApi(
    async (signal) => {
      const codes = await listQrCodes(restaurantId, signal)
      const wanted = codes.filter((c) => c.status === 'ACTIVE' && (!only || c.id === only))
      // SVG keeps sharp edges at any print size.
      return Promise.all(
        sortByTable(wanted).map(async (code) => ({
          ...code,
          image: await getQrImage(restaurantId, code.id, { format: 'svg' }, signal),
        })),
      )
    },
    [restaurantId, only],
  )

  return (
    <section>
      <div className="mb-8 space-y-4 print:hidden">
        <Link to="/admin/qr" className="text-sm font-medium text-brand-700 underline">
          Back to QR codes
        </Link>
        <h1 className="text-3xl font-semibold">Print QR codes</h1>
        <p className="text-ink-600">
          Print at full size (100%), then scan each code once before placing it on its table.
        </p>
        <Button disabled={!request.data?.length} onClick={() => window.print()}>
          Print
        </Button>
      </div>
      <LoadState request={request}>
        {(codes) =>
          codes.length === 0 ? (
            <p>There are no active codes to print.</p>
          ) : (
            <ul className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3 print:grid-cols-2 print:gap-[8mm]">
              {codes.map((code) => (
                <Card key={code.id} code={code} restaurantName={restaurantName} />
              ))}
            </ul>
          )
        }
      </LoadState>
    </section>
  )
}

function Card({ code, restaurantName }) {
  const [src, setSrc] = useState(null)
  useEffect(() => {
    const url = URL.createObjectURL(code.image)
    setSrc(url)
    return () => URL.revokeObjectURL(url)
  }, [code.image])

  return (
    <li className="flex break-inside-avoid flex-col items-center overflow-hidden rounded-3xl border border-ink-400 bg-white pb-5 text-center text-black [print-color-adjust:exact]">
      <p className="dark-food w-full px-4 py-4 font-display text-2xl leading-tight font-semibold break-words text-white">
        {restaurantName}
      </p>
      {src && <img src={src} alt={`QR code for ${code.tableNumber}`} className="size-[55mm]" />}
      <p className="font-medium">Scan to see the menu</p>
      <p className="mt-3 max-w-[90%] rounded-full bg-brand-600 px-6 py-1 font-display text-3xl font-semibold break-words text-white">{code.tableNumber}</p>
    </li>
  )
}
