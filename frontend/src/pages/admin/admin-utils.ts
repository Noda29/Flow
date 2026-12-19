import { useQueryClient } from '@tanstack/react-query'
import { tr } from '@/i18n/use-i18n'

/** `<input type="datetime-local">` value → ISO instant for the API. */
export function toInstant(local: string): string {
  return new Date(local).toISOString()
}

/** Invalidates every cached query of one generated hook (any params). */
export function useInvalidate() {
  const queryClient = useQueryClient()
  return (queryKey: readonly unknown[]) => queryClient.invalidateQueries({ queryKey: [queryKey[0]] })
}

export function confirmDelete(what: string): boolean {
  return window.confirm(tr('admin.confirmDelete', { what }))
}

/** Fetch all rows for dropdowns: backend caps page size at 100. */
export const ALL = { page: 0, size: 100 } as const
