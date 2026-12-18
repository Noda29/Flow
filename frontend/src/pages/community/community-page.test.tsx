import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'
import type { ChatResponse, MessageResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { CommunityPage, MESSAGES_POLL_MS } from './community-page'

vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ user: { id: 1 } }) }))

let chats = queryResult<ChatResponse[]>({ isPending: true })
let messages = queryResult<MessageResponse[]>({ isPending: true })
const useMessages = vi.fn((_chatId: number, _params: unknown, _options: unknown) => messages)
const send = mutationResult()
vi.mock('@/api/generated/community/community', () => ({
  useChats: () => chats,
  useMessages: (chatId: number, params: unknown, options: unknown) => useMessages(chatId, params, options),
  useSend: () => send,
  useOpenDirect: () => mutationResult(),
  getChatsQueryKey: () => ['/api/community/chats'],
  getMessagesQueryKey: (id: number) => [`/api/community/chats/${id}/messages`],
}))

describe('CommunityPage', () => {
  beforeEach(() => send.mutate.mockClear())

  it('should_open_chat_from_navigation_state_clear_it_and_allow_switching', () => {
    chats = queryResult({
      data: [
        { id: 9, kind: 'DIRECT', title: 'Бека' },
        { id: 2, kind: 'GROUP', title: 'D-23-2' },
      ],
    })
    messages = queryResult({ data: [] })
    let latestState: unknown = 'unset'
    function LocationProbe() {
      latestState = useLocation().state
      return null
    }
    render(
      <QueryClientProvider client={new QueryClient()}>
        <MemoryRouter initialEntries={[{ pathname: '/community', state: { chatId: 9 } }]}>
          <LocationProbe />
          <CommunityPage />
        </MemoryRouter>
      </QueryClientProvider>,
    )
    expect(useMessages).toHaveBeenLastCalledWith(9, expect.anything(), expect.anything())
    expect(latestState).toBeNull()

    fireEvent.click(screen.getByRole('button', { name: /D-23-2/ }))
    expect(useMessages).toHaveBeenLastCalledWith(2, expect.anything(), expect.anything())
  })

  it('should_show_skeleton_when_chats_are_loading', () => {
    chats = queryResult({ isPending: true })
    renderScreen(<CommunityPage />)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
  })

  it('should_show_empty_state_when_user_has_no_chats', () => {
    chats = queryResult({ data: [] })
    renderScreen(<CommunityPage />)
    expect(screen.getByText('Чатов пока нет')).toBeInTheDocument()
  })

  it('should_show_retry_when_chats_failed_to_load', () => {
    chats = queryResult({ isError: true })
    renderScreen(<CommunityPage />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_poll_messages_every_4_seconds_and_send_a_message_when_chat_is_open', () => {
    chats = queryResult({ data: [{ id: 9, kind: 'GROUP', title: 'D-23-2', lastMessage: 'Привет' }] })
    messages = queryResult({
      data: [
        { id: 2, authorId: 1, authorName: 'Я', body: 'Презентация к пятнице' },
        { id: 1, authorId: 5, authorName: 'Алексей', body: 'Дедлайн в пятницу' },
      ],
    })
    renderScreen(<CommunityPage />)
    fireEvent.click(screen.getByRole('button', { name: /D-23-2/ }))

    expect(MESSAGES_POLL_MS).toBe(4000)
    expect(useMessages).toHaveBeenLastCalledWith(9, expect.anything(), { query: { refetchInterval: 4000 } })
    // oldest first, even when the server returns the newest first
    const bodies = screen.getAllByText(/пятниц/).map((n) => n.textContent)
    expect(bodies).toEqual(['Дедлайн в пятницу', 'Презентация к пятнице'])

    fireEvent.change(screen.getByLabelText('Сообщение'), { target: { value: ' Всем привет ' } })
    fireEvent.click(screen.getByRole('button', { name: 'Отправить' }))
    expect(send.mutate).toHaveBeenCalledWith({ chatId: 9, data: { body: 'Всем привет' } })
  })

  it('should_show_empty_conversation_when_chat_has_no_messages', () => {
    chats = queryResult({ data: [{ id: 9, kind: 'GROUP', title: 'D-23-2' }] })
    messages = queryResult({ data: [] })
    renderScreen(<CommunityPage />)
    fireEvent.click(screen.getByRole('button', { name: /D-23-2/ }))
    expect(screen.getByText('Сообщений пока нет', { selector: 'p' })).toBeInTheDocument()
  })

  it('should_show_unread_badge_only_for_chats_with_unread_messages', () => {
    chats = queryResult({
      data: [
        { id: 1, kind: 'GROUP', title: 'D-23-2', unread: 3 },
        { id: 2, kind: 'DIRECT', title: 'Алексей', unread: 0 },
      ],
    })
    renderScreen(<CommunityPage />)
    expect(screen.getByLabelText('Непрочитанных: 3')).toHaveTextContent('3')
    expect(screen.queryByLabelText(/Непрочитанных: 0/)).not.toBeInTheDocument()
  })
})
