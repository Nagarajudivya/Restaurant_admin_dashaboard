import { listUsers, setUserActive } from '../../api/platformApi.js'
import Button from '../../components/ui/Button.jsx'
import StatusBadge from '../../components/ui/StatusBadge.jsx'
import { useAuth } from '../../hooks/useAuth.js'
import SearchList from '../../components/ui/SearchList.jsx'
import { useSearchList } from '../../hooks/useSearchList.js'

export default function UsersPage() {
  const { user: me } = useAuth()
  const list = useSearchList(listUsers)
  return (
    <section className="space-y-8">
      <h1 className="text-3xl font-semibold">Users</h1>
      <SearchList
        list={list}
        searchLabel="Search by name or email"
        emptyText="No users found."
        renderRow={(user) => (
          <>
            <div className="min-w-0">
              <p className="font-medium">{user.fullName}</p>
              <p className="text-sm break-all text-ink-600">{user.email}</p>
            </div>
            <div className="flex items-center gap-3">
              <StatusBadge active={user.active} />
              {user.id === me.id ? (
                <span className="text-sm text-ink-600">This is you</span>
              ) : (
                <Button
                  variant="secondary"
                  loading={list.busyId === user.id}
                  onClick={() => list.updateRow(user.id, () => setUserActive(user.id, !user.active))}
                >
                  {user.active ? 'Deactivate' : 'Activate'}
                </Button>
              )}
            </div>
          </>
        )}
      />
    </section>
  )
}
