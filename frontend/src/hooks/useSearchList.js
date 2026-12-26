import { useState } from 'react'
import { useApi } from './useApi.js'
import { useDebounce } from './useDebounce.js'
import { parseApiError } from '../utils/apiError.js'

/** A searchable, paged list whose rows can be changed. filters holds extra query values. */
export function useSearchList(fetchPage, filters = {}) {
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [actionError, setActionError] = useState(null)
  const [busyId, setBusyId] = useState(null)
  const settledSearch = useDebounce(search)
  const request = useApi(
    (signal) => fetchPage({ ...filters, search: settledSearch, page }, signal),
    [settledSearch, page, JSON.stringify(filters)],
  )

  async function run(id, action, onDone) {
    setBusyId(id)
    setActionError(null)
    try {
      onDone(await action())
    } catch (e) {
      setActionError(parseApiError(e).message)
    } finally {
      setBusyId(null)
    }
  }

  /** action must return the changed row. */
  const updateRow = (id, action) =>
    run(id, action, (updated) =>
      request.setData((old) => ({
        ...old,
        content: old.content.map((row) => (row.id === id ? updated : row)),
      })),
    )

  const removeRow = (id, action) =>
    run(id, action, () => {
      // Removing the only row of the last page would leave an empty page.
      if (request.data.content.length === 1 && page > 0) setPage(page - 1)
      else request.reload()
    })

  const changeSearch = (value) => {
    setSearch(value)
    setPage(0)
  }
  return { request, search, changeSearch, setPage, updateRow, removeRow, busyId, actionError }
}
