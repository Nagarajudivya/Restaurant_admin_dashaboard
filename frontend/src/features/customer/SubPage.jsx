import { useEffect } from 'react'
import { Link } from 'react-router'

/** Frame for the pages after the menu: starts at the top and offers a way back. */
export default function SubPage({ title, backTo, backLabel, children }) {
  useEffect(() => {
    document.title = title
    window.scrollTo(0, 0)
  }, [title])
  return (
    <>
      {backTo && (
        <Link to={backTo} className="inline-block py-2 font-medium text-brand-700 hover:underline">
          <span aria-hidden="true">← </span>
          {backLabel}
        </Link>
      )}
      <h1 className="mt-1 text-2xl font-semibold break-words">{title}</h1>
      {children}
    </>
  )
}
