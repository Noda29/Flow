import { fireEvent, screen, waitFor } from '@testing-library/react'
import { ICS_FILE_NAME } from '@/lib/download'
import { renderScreen } from '@/test/render'
import { ExportIcsButton } from './export-ics-button'

const exportCalendarIcs = vi.fn()
vi.mock('@/api/generated/calendar/calendar', () => ({
  exportCalendarIcs: (...args: unknown[]) => exportCalendarIcs(...args),
}))

describe('ExportIcsButton', () => {
  const createObjectURL = vi.fn(() => 'blob:flow-ics')
  const revokeObjectURL = vi.fn()
  let clicked: HTMLAnchorElement[] = []

  beforeEach(() => {
    exportCalendarIcs.mockReset()
    createObjectURL.mockClear()
    revokeObjectURL.mockClear()
    clicked = []
    // jsdom has no object URLs and does not navigate on click: record what would be downloaded.
    Object.assign(URL, { createObjectURL, revokeObjectURL })
    vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
      clicked.push(this)
    })
  })

  afterEach(() => vi.restoreAllMocks())

  it('should_download_ics_file_through_generated_client_when_clicked', async () => {
    const blob = new Blob(['BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n'], { type: 'text/calendar' })
    exportCalendarIcs.mockResolvedValue(blob)
    renderScreen(<ExportIcsButton />)

    fireEvent.click(screen.getByRole('button', { name: 'Экспорт в календарь (.ics)' }))

    await waitFor(() => expect(clicked).toHaveLength(1))
    expect(exportCalendarIcs).toHaveBeenCalledTimes(1)
    expect(createObjectURL).toHaveBeenCalledWith(blob)
    expect(clicked[0].download).toBe(ICS_FILE_NAME)
    expect(clicked[0].href).toBe('blob:flow-ics')
    // The temporary link is removed and the object URL released.
    expect(document.querySelector('a[download]')).toBeNull()
    expect(revokeObjectURL).toHaveBeenCalledWith('blob:flow-ics')
  })

  it('should_show_error_and_not_download_when_request_fails', async () => {
    exportCalendarIcs.mockRejectedValue(new Error('network'))
    renderScreen(<ExportIcsButton />)

    fireEvent.click(screen.getByRole('button', { name: 'Экспорт в календарь (.ics)' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Не удалось скачать файл календаря')
    expect(clicked).toHaveLength(0)
  })

  it('should_disable_button_while_file_is_prepared', async () => {
    exportCalendarIcs.mockReturnValue(new Promise(() => {}))
    renderScreen(<ExportIcsButton />)

    fireEvent.click(screen.getByRole('button', { name: 'Экспорт в календарь (.ics)' }))

    expect(await screen.findByRole('button', { name: 'Готовим файл…' })).toBeDisabled()
  })
})
