import { useState } from 'react'
import { parseApiError } from '../utils/apiError.js'

/** Holds form values, validation errors and the submitting and saved states. */
export function useForm({ initialValues, validate, onSubmit }) {
  const [values, setValues] = useState(initialValues)
  const [errors, setErrors] = useState({})
  const [formError, setFormError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [saved, setSaved] = useState(false)

  const field = (name) => ({
    name,
    value: values[name],
    error: errors[name],
    onChange: (event) => {
      const { type, checked } = event.target
      const value = type === 'checkbox' ? checked : event.target.value
      setSaved(false)
      setValues((old) => ({ ...old, [name]: value }))
      setErrors((old) => ({ ...old, [name]: undefined }))
    },
  })

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return
    const found = validate(values)
    setErrors(found)
    setFormError(null)
    setSaved(false)
    if (Object.keys(found).length > 0) return

    setSubmitting(true)
    try {
      await onSubmit(values)
      setSaved(true)
    } catch (error) {
      const { message, fields } = parseApiError(error)
      setErrors(fields)
      setFormError(message)
    } finally {
      setSubmitting(false)
    }
  }

  const reset = () => {
    setValues(initialValues)
    setErrors({})
    setFormError(null)
  }

  return { values, field, formError, submitting, saved, handleSubmit, reset }
}
