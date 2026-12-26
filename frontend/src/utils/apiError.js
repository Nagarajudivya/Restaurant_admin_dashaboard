/** Converts an Axios error into { message, fields } for display. */
export function parseApiError(error) {
  const body = error.response?.data
  if (body?.message) {
    const fields = Object.fromEntries((body.fieldErrors ?? []).map((e) => [e.field, e.message]))
    return { message: body.message, fields }
  }
  if (!error.response || error.response.status >= 500) {
    return { message: 'Cannot reach the server. Please try again in a moment.', fields: {} }
  }
  return { message: 'Something went wrong. Please try again.', fields: {} }
}
