import { useState } from 'react'
import { Link } from 'react-router'
import { generateQrCodes, getQrImage, listQrCodes, replaceQrCode, setQrStatus } from '../../api/qrApi.js'
import { listTables } from '../../api/tableApi.js'
import Alert from '../../components/ui/Alert.jsx'
import Button from '../../components/ui/Button.jsx'
import ConfirmButton from '../../components/ui/ConfirmButton.jsx'
import LoadState from '../../components/ui/LoadState.jsx'
import StatusBadge from '../../components/ui/StatusBadge.jsx'
import { useApi } from '../../hooks/useApi.js'
import { useRestaurant } from '../../hooks/useRestaurant.js'
import { parseApiError } from '../../utils/apiError.js'
import { downloadBlob } from '../../utils/downloadBlob.js'
import { sortByTable } from '../../utils/sortTables.js'

const MAX_PER_REQUEST = 100
const linkStyle =
  'rounded-full border border-ink-300 bg-white px-4 py-2.5 text-sm font-semibold hover:border-brand-600 hover:bg-brand-50'

export default function QrCodesPage() {
  const { restaurantId } = useRestaurant().current
  const request = useApi(
    async (signal) => {
      const [tables, codes] = await Promise.all([
        listTables(restaurantId, signal),
        listQrCodes(restaurantId, signal),
      ])
      return { tables, codes }
    },
    [restaurantId],
  )
  return (
    <section className="max-w-4xl space-y-6">
      <div>
        <h1 className="text-3xl font-semibold">QR codes</h1>
        <p className="mt-1 text-ink-600">
          Customers scan the code on their table to open your menu. Menu changes appear at once, without
          printing again.
        </p>
      </div>
      <LoadState request={request}>
        {({ tables, codes }) =>
          tables.length === 0 ? (
            <p>
              <Link to="/admin/tables" className="font-medium text-brand-700 underline">
                Add a table
              </Link>{' '}
              first, then create its code here.
            </p>
          ) : (
            <CodeList
              restaurantId={restaurantId}
              tables={tables}
              codes={codes}
              onChanged={request.reload}
            />
          )
        }
      </LoadState>
    </section>
  )
}

function CodeList({ restaurantId, tables, codes, onChanged }) {
  // "all", a table ID, or null when nothing is running.
  const [busy, setBusy] = useState(null)
  const [error, setError] = useState(null)
  const codeOf = new Map(codes.map((code) => [code.tableId, code]))
  const missing = tables.filter((table) => !codeOf.has(table.id)).map((table) => table.id)

  async function run(key, action, reload = true) {
    setBusy(key)
    setError(null)
    try {
      await action()
      if (reload) onChanged()
    } catch (e) {
      setError(parseApiError(e).message)
    } finally {
      setBusy(null)
    }
  }

  const download = (code, format) =>
    run(
      code.tableId,
      async () => {
        const image = await getQrImage(restaurantId, code.id, { format, size: 1024 })
        downloadBlob(image, `table-${code.tableNumber.replace(/[^\p{L}\p{N}]+/gu, '-')}.${format}`)
      },
      false,
    )

  return (
    <div className="space-y-5">
      {codes.length > 0 && new URL(codes[0].url).hostname === 'localhost' && (
        <p className="rounded-xl border border-brand-200 bg-brand-50 px-4 py-3 text-ink-900">
          These codes open “localhost”, which works only on this computer. To scan with a phone, set
          APP_PUBLIC_BASE_URL in backend/.env.
        </p>
      )}
      <div className="flex flex-wrap items-center gap-3">
        {missing.length > 0 && (
          <Button
            loading={busy === 'all'}
            onClick={() =>
              run('all', () => generateQrCodes(restaurantId, missing.slice(0, MAX_PER_REQUEST)))
            }
          >
            {missing.length === 1
              ? 'Create the missing code'
              : `Create ${Math.min(missing.length, MAX_PER_REQUEST)} missing codes`}
          </Button>
        )}
        {codes.some((code) => code.status === 'ACTIVE') && (
          <Link to="/admin/qr/print" className={linkStyle}>
            Print all active codes
          </Link>
        )}
      </div>
      {error && <Alert>{error}</Alert>}
      <ul className="divide-y divide-ink-200 panel">
        {sortByTable(tables).map((table) => {
          const code = codeOf.get(table.id)
          return (
            <li key={table.id} className="flex flex-wrap items-center justify-between gap-4 px-5 py-4">
              <div className="min-w-0">
                <p className="flex items-center gap-3 font-medium break-words">
                  {table.tableNumber}
                  {code && <StatusBadge active={code.status === 'ACTIVE'} />}
                </p>
                {code ? (
                  <a
                    href={code.url}
                    target="_blank"
                    rel="noreferrer"
                    className="text-sm text-brand-700 underline"
                  >
                    Open customer page
                  </a>
                ) : (
                  <p className="text-sm text-ink-600">No code yet</p>
                )}
                {code?.expiresAt && (
                  <p className="text-sm text-ink-600">
                    Expires {new Date(code.expiresAt).toLocaleString()}
                  </p>
                )}
              </div>
              {code ? (
                <div className="flex flex-wrap items-center gap-2" aria-busy={busy === table.id}>
                  <Button variant="secondary" disabled={busy !== null} onClick={() => download(code, 'png')}>
                    PNG
                  </Button>
                  <Button variant="secondary" disabled={busy !== null} onClick={() => download(code, 'svg')}>
                    SVG
                  </Button>
                  {code.status === 'ACTIVE' && (
                    <Link to={`/admin/qr/print?code=${code.id}`} className={linkStyle}>
                      Print
                    </Link>
                  )}
                  <Button
                    variant="secondary"
                    disabled={busy !== null}
                    onClick={() =>
                      run(table.id, () =>
                        setQrStatus(restaurantId, code.id, code.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'),
                      )
                    }
                  >
                    {code.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}
                  </Button>
                  <ConfirmButton
                    label="Replace"
                    question="The printed code will stop working. Replace it?"
                    confirmLabel="Yes, replace"
                    loading={busy === table.id}
                    onConfirm={() => run(table.id, () => replaceQrCode(restaurantId, code.id))}
                  />
                </div>
              ) : (
                <Button
                  variant="secondary"
                  loading={busy === table.id}
                  disabled={busy !== null}
                  onClick={() => run(table.id, () => generateQrCodes(restaurantId, [table.id]))}
                >
                  Create code
                </Button>
              )}
            </li>
          )
        })}
      </ul>
    </div>
  )
}
