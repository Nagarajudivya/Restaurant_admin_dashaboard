import Alert from './Alert.jsx'
import LoadState from './LoadState.jsx'
import Pagination from './Pagination.jsx'
import TextField from './TextField.jsx'

export default function SearchList({ list, searchLabel, emptyText, renderRow, filters }) {
  return (
    <div className="space-y-5">
      <div className="grid max-w-2xl gap-5 sm:grid-cols-2">
        <TextField
          label={searchLabel}
          type="search"
          value={list.search}
          onChange={(e) => list.changeSearch(e.target.value)}
        />
        {filters}
      </div>
      {list.actionError && <Alert>{list.actionError}</Alert>}
      <LoadState request={list.request}>
        {(result) =>
          result.content.length === 0 ? (
            <p className="py-8 text-ink-600">{emptyText}</p>
          ) : (
            <>
              <ul className="divide-y divide-ink-200 panel">
                {result.content.map((row) => (
                  <li key={row.id} className="flex flex-wrap items-center justify-between gap-4 px-5 py-4">
                    {renderRow(row)}
                  </li>
                ))}
              </ul>
              <Pagination page={result.page} totalPages={result.totalPages} onChange={list.setPage} />
            </>
          )
        }
      </LoadState>
    </div>
  )
}
