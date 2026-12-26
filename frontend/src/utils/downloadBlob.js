export function downloadBlob(blob, fileName) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.click()
  // Some browsers start the download a moment later, so the address must live a little longer.
  setTimeout(() => URL.revokeObjectURL(url), 10_000)
}
