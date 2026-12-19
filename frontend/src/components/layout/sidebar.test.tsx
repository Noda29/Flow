import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import type { Role } from '@/auth/roles'
import { I18nProvider } from '@/i18n/i18n-provider'
import { LANGUAGES, MESSAGES, type Language } from '@/i18n/messages'
import { setCurrentLanguage } from '@/i18n/use-i18n'
import { Sidebar } from './sidebar'

const auth = vi.hoisted(() => ({ role: 'STUDENT' as string }))
vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ role: auth.role }) }))

function renderSidebar(role: Role, lang: Language = 'ru') {
  auth.role = role
  return render(
    <I18nProvider initial={lang}>
      <MemoryRouter>
        <Sidebar />
      </MemoryRouter>
    </I18nProvider>,
  )
}

const linkTo = (path: string) => screen.queryAllByRole('link').find((a) => a.getAttribute('href') === path)

describe('Sidebar', () => {
  afterEach(() => setCurrentLanguage('ru'))

  it('should_show_flow_assistant_after_progress_when_user_is_student', () => {
    renderSidebar('STUDENT')
    const link = screen.getByRole('link', { name: 'Помощник Флоу' })
    expect(link).toHaveAttribute('href', '/assistant')
    expect(screen.queryByRole('link', { name: 'Радар рисков' })).not.toBeInTheDocument()

    const paths = screen.getAllByRole('link').map((a) => a.getAttribute('href'))
    expect(paths).toHaveLength(10)
    expect(paths.indexOf('/assistant')).toBe(paths.indexOf('/progress') + 1)
  })

  it('should_show_risk_radar_when_user_is_curator', () => {
    renderSidebar('CURATOR')
    expect(screen.getByRole('link', { name: 'Радар рисков' })).toHaveAttribute('href', '/assistant')
    expect(screen.queryByRole('link', { name: 'Помощник Флоу' })).not.toBeInTheDocument()
  })

  it('should_show_risk_radar_when_user_is_admin', () => {
    renderSidebar('ADMIN')
    expect(screen.getByRole('link', { name: 'Радар рисков' })).toHaveAttribute('href', '/assistant')
  })

  it('should_hide_assistant_item_when_user_is_teacher', () => {
    renderSidebar('TEACHER')
    expect(linkTo('/assistant')).toBeUndefined()
    expect(screen.queryByRole('link', { name: 'Помощник Флоу' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Радар рисков' })).not.toBeInTheDocument()
  })

  it('should_translate_assistant_item_when_language_is_english_or_kyrgyz', () => {
    const { unmount } = renderSidebar('STUDENT', 'en')
    expect(linkTo('/assistant')).toHaveTextContent('Flow assistant')
    unmount()

    renderSidebar('CURATOR', 'ky')
    expect(linkTo('/assistant')).toHaveTextContent('Тобокелдик радары')
  })

  it('should_keep_navigation_list_scrollable_when_screen_is_short', () => {
    renderSidebar('STUDENT')
    expect(screen.getByRole('list')).toHaveClass('overflow-y-auto', 'min-h-0', 'flex-1')
  })

  it('should_have_same_keys_in_every_language_when_menu_keys_were_added', () => {
    const keys = Object.keys(MESSAGES.ru).sort()
    for (const lang of LANGUAGES) expect(Object.keys(MESSAGES[lang]).sort()).toEqual(keys)
  })
})
