import { Check, ChevronDown, Globe } from 'lucide-react'
import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'
import { cn } from '@/lib/utils'
import { LANGUAGE_LABELS, LANGUAGES, type Language } from './messages'
import { useI18n } from './use-i18n'

/**
 * RU / EN / KG in the top bar: a FLOW-styled dropdown instead of the native <select> (which drew a white system
 * box with blue highlight). Closes on Escape, on a click outside and after a choice; arrows move between languages.
 */
export function LanguageSwitcher({ className }: { className?: string }) {
  const { lang, setLang, t } = useI18n()
  const [open, setOpen] = useState(false)
  const rootRef = useRef<HTMLDivElement>(null)
  const triggerRef = useRef<HTMLButtonElement>(null)
  const itemRefs = useRef<(HTMLButtonElement | null)[]>([])
  const menuId = useId()

  // Close on a click outside and on Escape (focus goes back to the button).
  useEffect(() => {
    if (!open) return
    const onPointer = (e: PointerEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setOpen(false)
    }
    const onKey = (e: globalThis.KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false)
        triggerRef.current?.focus()
      }
    }
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  // On open, focus the current language so the keyboard starts from it.
  useEffect(() => {
    if (open) itemRefs.current[LANGUAGES.indexOf(lang)]?.focus()
  }, [open, lang])

  const choose = (next: Language) => {
    setLang(next)
    setOpen(false)
    triggerRef.current?.focus()
  }

  const onMenuKey = (e: KeyboardEvent<HTMLDivElement>) => {
    const items = itemRefs.current
    const index = items.findIndex((item) => item === document.activeElement)
    const move = (to: number) => {
      e.preventDefault()
      items[(to + items.length) % items.length]?.focus()
    }
    if (e.key === 'ArrowDown') move(index + 1)
    else if (e.key === 'ArrowUp') move(index - 1)
    else if (e.key === 'Home') move(0)
    else if (e.key === 'End') move(items.length - 1)
    else if (e.key === 'Tab') setOpen(false)
  }

  return (
    <div ref={rootRef} className={cn('relative', className)}>
      <button
        ref={triggerRef}
        type="button"
        aria-label={t('lang.label')}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls={open ? menuId : undefined}
        title={LANGUAGE_LABELS[lang].name}
        onClick={() => setOpen((v) => !v)}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown' && !open) {
            e.preventDefault()
            setOpen(true)
          }
        }}
        className={cn(
          'flex h-10 items-center gap-1.5 rounded-control px-2.5 text-sm font-semibold text-foreground transition-colors',
          'hover:bg-primary-soft focus-visible:ring-2 focus-visible:ring-primary focus-visible:outline-none',
          open && 'bg-primary-soft',
        )}
      >
        <Globe className="size-4 text-primary" aria-hidden />
        <span>{LANGUAGE_LABELS[lang].short}</span>
        <ChevronDown className={cn('size-4 text-muted-foreground transition-transform', open && 'rotate-180')} aria-hidden />
      </button>

      {open && (
        <div
          id={menuId}
          role="menu"
          aria-label={t('lang.choose')}
          onKeyDown={onMenuKey}
          className="absolute top-12 right-0 z-50 w-44 rounded-control border border-border bg-surface p-1 shadow-card"
        >
          {LANGUAGES.map((l, i) => {
            const active = l === lang
            return (
              <button
                key={l}
                ref={(el) => {
                  itemRefs.current[i] = el
                }}
                type="button"
                role="menuitem"
                lang={l}
                aria-current={active || undefined}
                onClick={() => choose(l)}
                className={cn(
                  'flex w-full items-center gap-2 rounded-[0.6rem] px-3 py-2 text-left text-sm transition-colors outline-none',
                  'focus-visible:ring-2 focus-visible:ring-primary',
                  active ? 'bg-primary-soft font-semibold text-primary' : 'text-foreground hover:bg-surface-muted focus:bg-surface-muted',
                )}
              >
                <span className="w-7 shrink-0 text-xs font-bold tracking-wide">{LANGUAGE_LABELS[l].short}</span>
                <span className="flex-1 truncate">{LANGUAGE_LABELS[l].name}</span>
                {active && <Check className="size-4 shrink-0" aria-hidden />}
              </button>
            )
          })}
        </div>
      )}
    </div>
  )
}
