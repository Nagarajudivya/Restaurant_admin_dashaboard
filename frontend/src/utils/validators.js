// These give quick feedback. The backend repeats every check, because browser checks can be bypassed.
const required = (value, message) => (value.trim() ? null : message)

export const validateEmail = (value) =>
  required(value, 'Enter your email') ??
  (/^\S+@\S+$/.test(value.trim()) ? null : 'Enter a valid email')

export function validateNewPassword(value) {
  if (value.length < 10) return 'Use at least 10 characters'
  if (new TextEncoder().encode(value).length > 72) return 'Use at most 72 characters'
  return null
}

export const validateName = (value, label) =>
  value.trim().length >= 2 ? null : `Enter ${label} (at least 2 characters)`

/** Runs { field: errorOrNull } and keeps only the errors. */
export const onlyErrors = (results) =>
  Object.fromEntries(Object.entries(results).filter(([, message]) => message))

export const validatePrice = (value) =>
  /^\d{1,5}(\.\d{1,2})?$/.test(value.trim())
    ? null
    : 'Enter a price up to 99999.99, with at most two decimals'

export const validateOrder = (value) =>
  /^\d{1,4}$/.test(value.trim()) ? null : 'Enter a whole number from 0 to 9999'

export const validateOptionalPhone = (value) =>
  value.trim() === '' || /^[+0-9][0-9 ()-]{5,19}$/.test(value.trim()) ? null : 'Enter a valid phone number'
