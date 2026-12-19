import { useMutation } from '@tanstack/react-query'
import { Download } from 'lucide-react'
import { exportCalendarIcs } from '@/api/generated/calendar/calendar'
import { problemMessage } from '@/api/http'
import { Button } from '@/components/ui/button'
import { ICS_FILE_NAME, saveBlob } from '@/lib/download'
import { cn } from '@/lib/utils'
import { useI18n } from '@/i18n/use-i18n'

/**
 * «Экспорт в календарь (.ics)»: downloads the user's lessons, deadlines and events (a week back, two months ahead)
 * for Google Calendar, Outlook or a phone. The request goes through the generated client, so the JWT is attached by
 * the shared `http` instance; the client already asks for a Blob (`responseType: 'blob'`).
 */
export function ExportIcsButton({ className }: { className?: string }) {
  const { t } = useI18n()
  const download = useMutation({
    mutationFn: () => exportCalendarIcs(),
    onSuccess: (blob) => saveBlob(blob, ICS_FILE_NAME),
  })

  return (
    <div className={cn('flex flex-col items-end gap-1', className)}>
      <Button variant="outline" size="sm" disabled={download.isPending} onClick={() => download.mutate()}>
        <Download className="size-4" aria-hidden />
        {download.isPending ? t('ics.preparing') : t('ics.export')}
      </Button>
      {download.isError && (
        <p role="alert" className="text-xs text-danger">
          {problemMessage(download.error, t('ics.error'))}
        </p>
      )}
    </div>
  )
}
