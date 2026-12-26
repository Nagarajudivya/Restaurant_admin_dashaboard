import { useId, useState } from 'react'
import { parseApiError } from '../../utils/apiError.js'
import { prepareImage } from '../../utils/prepareImage.js'

export default function ImageUpload({ label, url, onUpload, className = 'h-32 w-32' }) {
  const id = useId()
  const [status, setStatus] = useState({ busy: false, error: null })

  async function handleChange(event) {
    const input = event.target
    const file = input.files[0]
    if (!file) return
    setStatus({ busy: true, error: null })
    let image
    try {
      image = await prepareImage(file)
    } catch {
      input.value = ''
      setStatus({ busy: false, error: 'This file could not be read as an image. Try a JPEG or PNG.' })
      return
    }
    try {
      await onUpload(image)
      setStatus({ busy: false, error: null })
    } catch (e) {
      setStatus({ busy: false, error: parseApiError(e).message })
    }
    input.value = '' // lets the same file be chosen again
  }

  return (
    <div>
      <p className="mb-1.5 text-sm font-medium text-ink-700">{label}</p>
      <div className={`grid place-items-center overflow-hidden rounded-xl border border-ink-300 bg-ink-100 ${className}`}>
        {url ? (
          <img src={url} alt={label} className="h-full w-full object-cover" />
        ) : (
          <span className="text-sm text-ink-500">No image</span>
        )}
      </div>
      <label
        htmlFor={id}
        className="mt-2 inline-block cursor-pointer text-sm font-medium text-brand-700 underline focus-within:outline-2"
      >
        {status.busy ? 'Uploading…' : url ? `Change ${label.toLowerCase()}` : `Upload ${label.toLowerCase()}`}
        <input
          id={id}
          type="file"
          accept="image/*"
          onChange={handleChange}
          disabled={status.busy}
          className="sr-only"
        />
      </label>
      {status.error && (
        <p role="alert" className="mt-1 text-sm text-red-700">
          {status.error}
        </p>
      )}
    </div>
  )
}
