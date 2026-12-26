import { useState } from 'react'
import Button from './Button.jsx'

/** Asks once more before running something that cannot be undone. */
export default function ConfirmButton({
  label,
  question,
  confirmLabel = 'Yes, delete',
  cancelLabel = 'Cancel',
  onConfirm,
  loading,
}) {
  const [asking, setAsking] = useState(false)
  if (!asking) {
    return (
      <Button variant="secondary" loading={loading} onClick={() => setAsking(true)}>
        {label}
      </Button>
    )
  }
  return (
    <span role="group" aria-label={question} className="flex flex-wrap items-center gap-2">
      <span className="text-sm font-medium">{question}</span>
      <Button
        autoFocus
        variant="danger"
        onClick={() => {
          setAsking(false)
          onConfirm()
        }}
      >
        {confirmLabel}
      </Button>
      <Button variant="secondary" onClick={() => setAsking(false)}>
        {cancelLabel}
      </Button>
    </span>
  )
}
