import { act, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { Sidebar } from '@/components/layout/sidebar'
import { formatDate, formatDateTime, formatDayMonth, formatLongDate, formatShortWeekday, formatWeekRange, TASK_STATUS } from '@/lib/format'
import { I18nProvider } from './i18n-provider'
import { LanguageSwitcher } from './language-switcher'
import { LANGUAGES, MESSAGES, type Message } from './messages'
import { setCurrentLanguage, storedLanguage, translate } from './use-i18n'

vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role: 'STUDENT' }) }))

/** {placeholders} of a message (all plural forms together), sorted. */
function placeholders(message: Message): string[] {
  const texts = typeof message === 'string' ? [message] : Object.values(message)
  return [...new Set(texts.flatMap((text) => [...(text ?? '').matchAll(/\{(\w+)\}/g)].map((m) => m[1])))].sort()
}

function renderSwitcher() {
  return render(
    <I18nProvider>
      <MemoryRouter>
        <p>outside</p>
        <LanguageSwitcher />
        <Sidebar />
      </MemoryRouter>
    </I18nProvider>,
  )
}

describe('i18n dictionaries', () => {
  it('should_have_same_keys_in_every_language_when_dictionaries_are_compared', () => {
    const keys = Object.keys(MESSAGES.ru).sort()
    expect(keys.length).toBeGreaterThan(500)
    for (const lang of LANGUAGES) expect(Object.keys(MESSAGES[lang]).sort()).toEqual(keys)
  })

  it('should_have_same_placeholders_and_no_empty_texts_when_languages_are_compared', () => {
    for (const key of Object.keys(MESSAGES.ru) as (keyof typeof MESSAGES.ru)[]) {
      const expected = placeholders(MESSAGES.ru[key])
      for (const lang of LANGUAGES) {
        const message = MESSAGES[lang][key]
        expect(placeholders(message), `${lang}: ${key}`).toEqual(expected)
        const texts = typeof message === 'string' ? [message] : Object.values(message)
        for (const text of texts) expect(text?.trim(), `${lang}: ${key}`).not.toBe('')
      }
    }
  })

  it('should_fill_placeholders_when_text_has_variables', () => {
    expect(translate('ru', 'dashboard.doneOf', { done: 3, total: 5 })).toBe('3 из 5')
    expect(translate('en', 'dashboard.doneOf', { done: 3, total: 5 })).toBe('3 of 5')
    expect(translate('ky', 'dashboard.doneOf', { done: 3, total: 5 })).toBe('5 ичинен 3')
  })

  it('should_pick_russian_plural_form_when_count_changes', () => {
    expect(translate('ru', 'dashboard.highRisk', { n: 1 })).toBe('1 задача с высоким риском не успеть к сроку')
    expect(translate('ru', 'dashboard.highRisk', { n: 3 })).toBe('3 задачи с высоким риском не успеть к сроку')
    expect(translate('ru', 'dashboard.highRisk', { n: 11 })).toBe('11 задач с высоким риском не успеть к сроку')
    expect(translate('en', 'dashboard.highRisk', { n: 1 })).toBe('1 task at high risk of missing the deadline')
    expect(translate('en', 'dashboard.highRisk', { n: 2 })).toBe('2 tasks at high risk of missing the deadline')
  })

  it('should_fall_back_to_russian_when_stored_language_is_unknown', () => {
    localStorage.setItem('flow.lang', 'de')
    expect(storedLanguage()).toBe('ru')
    localStorage.setItem('flow.lang', 'ky')
    expect(storedLanguage()).toBe('ky')
    localStorage.clear()
  })
})

describe('format helpers follow the language', () => {
  afterEach(() => setCurrentLanguage('ru'))

  it('should_translate_weekdays_statuses_and_months_when_language_changes', () => {
    // 2026-12-14 is a Monday.
    setCurrentLanguage('ru')
    expect(formatShortWeekday('2026-12-14')).toBe('Пн')
    expect(TASK_STATUS.DONE.label).toBe('Готово')
    expect(formatDayMonth('2026-12-20T12:00:00')).toBe('20 декабря')

    setCurrentLanguage('en')
    expect(formatShortWeekday('2026-12-14')).toBe('Mon')
    expect(formatShortWeekday('2026-12-20')).toBe('Sun')
    expect(TASK_STATUS.DONE.label).toBe('Done')
    expect(formatDayMonth('2026-12-20T12:00:00')).toBe('December 20')

    setCurrentLanguage('ky')
    expect(formatShortWeekday('2026-12-14')).toBe('Дш')
    expect(formatShortWeekday('2026-12-20')).toBe('Жш')
    expect(TASK_STATUS.DONE.label).toBe('Даяр')
  })

  it('should_format_kyrgyz_dates_from_dictionary_when_intl_has_no_kyrgyz', () => {
    // Chrome falls back to Russian for ky in Intl, so Kyrgyz must never depend on it.
    setCurrentLanguage('ky')
    const sunday = new Date(2026, 11, 20, 14, 5)
    expect(formatLongDate(sunday)).toBe('20-декабрь, жекшемби')
    expect(formatDayMonth('2026-12-20T12:00:00')).toBe('20-декабрь')
    expect(formatWeekRange(sunday)).toBe('14 – 20-декабрь')
    expect(formatDate(sunday, { month: 'long', year: 'numeric' })).toBe('2026-ж. декабрь')
    expect(formatDate(sunday, { month: 'short' })).toBe('дек.')
    expect(formatDateTime(sunday.toISOString())).toBe('20-дек., 14:05')
    expect(formatLongDate(sunday)).not.toMatch(/воскресенье|декабря/)
  })
})

describe('LanguageSwitcher', () => {
  beforeEach(() => localStorage.clear())
  afterEach(() => setCurrentLanguage('ru'))

  it('should_open_menu_with_three_languages_when_trigger_is_clicked', () => {
    renderSwitcher()
    const trigger = screen.getByRole('button', { name: 'Язык интерфейса' })
    expect(trigger).toHaveAttribute('aria-expanded', 'false')
    expect(screen.queryByRole('menu')).not.toBeInTheDocument()

    fireEvent.click(trigger)
    expect(trigger).toHaveAttribute('aria-expanded', 'true')
    const items = screen.getAllByRole('menuitem')
    expect(items.map((i) => i.textContent)).toEqual(['RUРусский', 'ENEnglish', 'KGКыргызча'])
    expect(items[0]).toHaveAttribute('aria-current', 'true')
    // The current language gets the focus, so the keyboard starts from it.
    expect(items[0]).toHaveFocus()
  })

  it('should_translate_menu_and_remember_choice_when_language_is_chosen', () => {
    renderSwitcher()
    expect(screen.getByRole('link', { name: 'Обучение' })).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Язык интерфейса' }))
    fireEvent.click(screen.getByRole('menuitem', { name: /Кыргызча/ }))

    expect(screen.queryByRole('menu')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Окуу' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Негизги меню' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Интерфейстин тили' })).toHaveTextContent('KG')
    expect(localStorage.getItem('flow.lang')).toBe('ky')
    expect(document.documentElement.lang).toBe('ky')
    expect(document.title).toBe('FLOW — кыймылдагы билим')

    fireEvent.click(screen.getByRole('button', { name: 'Интерфейстин тили' }))
    fireEvent.click(screen.getByRole('menuitem', { name: /English/ }))
    expect(screen.getByRole('link', { name: 'Learning' })).toBeInTheDocument()
    expect(document.documentElement.lang).toBe('en')
    expect(document.title).toBe('FLOW — knowledge in motion')
  })

  it('should_close_menu_and_return_focus_when_escape_is_pressed', () => {
    renderSwitcher()
    const trigger = screen.getByRole('button', { name: 'Язык интерфейса' })
    fireEvent.click(trigger)
    expect(screen.getByRole('menu')).toBeInTheDocument()

    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByRole('menu')).not.toBeInTheDocument()
    expect(trigger).toHaveAttribute('aria-expanded', 'false')
    expect(trigger).toHaveFocus()
    expect(localStorage.getItem('flow.lang')).toBeNull()
  })

  it('should_close_menu_without_change_when_clicked_outside', () => {
    renderSwitcher()
    fireEvent.click(screen.getByRole('button', { name: 'Язык интерфейса' }))
    expect(screen.getByRole('menu')).toBeInTheDocument()

    fireEvent.pointerDown(screen.getByText('outside'))
    expect(screen.queryByRole('menu')).not.toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Обучение' })).toBeInTheDocument()
  })

  it('should_move_focus_with_arrows_and_choose_with_enter_when_keyboard_is_used', () => {
    renderSwitcher()
    const trigger = screen.getByRole('button', { name: 'Язык интерфейса' })
    act(() => trigger.focus())
    fireEvent.keyDown(trigger, { key: 'ArrowDown' })
    const menu = screen.getByRole('menu')
    const items = screen.getAllByRole('menuitem')
    expect(items[0]).toHaveFocus()

    fireEvent.keyDown(menu, { key: 'ArrowDown' })
    expect(items[1]).toHaveFocus()
    fireEvent.keyDown(menu, { key: 'ArrowUp' })
    fireEvent.keyDown(menu, { key: 'ArrowUp' })
    expect(items[2]).toHaveFocus()

    fireEvent.click(items[1])
    expect(screen.getByRole('link', { name: 'Learning' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Interface language' })).toHaveFocus()
  })
})
