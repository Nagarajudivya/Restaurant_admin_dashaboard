import Alert from './Alert.jsx'
import Button from './Button.jsx'
import PageLoader from './PageLoader.jsx'

/** Shows loading and error states for useApi. Content that has arrived stays below a later error. */
export default function LoadState({ request, children }) {
  if (request.data === null && !request.error) return <PageLoader />
  return (
    <>
      {request.error && (
        <div className="space-y-3">
          <Alert>{request.error}</Alert>
          <Button variant="secondary" onClick={request.reload}>
            Try again
          </Button>
        </div>
      )}
      {request.data !== null && children(request.data)}
    </>
  )
}
