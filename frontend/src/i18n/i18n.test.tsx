import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { Sidebar } from '@/components/layout/sidebar'
import { I18nProvider } from './i18n-provider'
import { LanguageSwitcher } from './language-switcher'
import { LANGUAGES, MESSAGES } from './messages'
import { storedLanguage, translate } from './use-i18n'

vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role: 'STUDENT' }) }))

describe('i18n', () => {
  beforeEach(() => localStorage.clear())

  it('should_have_same_keys_in_every_language_when_dictionaries_are_compared', () => {
    const keys = Object.keys(MESSAGES.ru).sort()
    for (const lang of LANGUAGES) expect(Object.keys(MESSAGES[lang]).sort()).toEqual(keys)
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
  })

  it('should_translate_menu_and_remember_choice_when_language_is_switched', () => {
    render(
      <I18nProvider>
        <MemoryRouter>
          <LanguageSwitcher />
          <Sidebar />
        </MemoryRouter>
      </I18nProvider>,
    )
    expect(screen.getByRole('link', { name: 'Обучение' })).toBeInTheDocument()

    fireEvent.change(screen.getByRole('combobox', { name: 'Язык интерфейса' }), { target: { value: 'ky' } })
    expect(screen.getByRole('link', { name: 'Окуу' })).toBeInTheDocument()
    expect(screen.getByRole('navigation', { name: 'Негизги меню' })).toBeInTheDocument()
    expect(localStorage.getItem('flow.lang')).toBe('ky')
    expect(document.documentElement.lang).toBe('ky')

    fireEvent.change(screen.getByRole('combobox', { name: 'Интерфейстин тили' }), {
      target: { value: 'en' },
    })
    expect(screen.getByRole('link', { name: 'Learning' })).toBeInTheDocument()
    expect(document.documentElement.lang).toBe('en')
  })
})
