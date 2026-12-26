const MAX_SIDE = 1600

/**
 * Redraws a photo in the browser before upload. This applies the camera's rotation, which the server
 * would otherwise lose, and turns a 10 MB phone photo into a few hundred KB.
 */
export async function prepareImage(file) {
  const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' })
  const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.max(1, Math.round(bitmap.width * scale))
  canvas.height = Math.max(1, Math.round(bitmap.height * scale))
  canvas.getContext('2d').drawImage(bitmap, 0, 0, canvas.width, canvas.height)
  bitmap.close()

  // PNG keeps transparent logos transparent; photos are far smaller as JPEG.
  const type = file.type === 'image/png' ? 'image/png' : 'image/jpeg'
  const blob = await new Promise((resolve) => {
    canvas.toBlob(resolve, type, 0.9)
  })
  if (!blob) throw new Error('The browser could not convert this image')
  return blob
}
