/** Name of the calendar file, the same as in the backend's Content-Disposition. */
export const ICS_FILE_NAME = 'flow-schedule.ics'

/** Saves a Blob as a file: a temporary <a download> on an object URL, released right after the click. */
export function saveBlob(blob: Blob, fileName: string) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  document.body.append(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
