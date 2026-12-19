import { useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, Send, UserPlus } from 'lucide-react'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router'
import type { ChatResponse, MessageResponse } from '@/api/generated/model'
import {
  getChatsQueryKey,
  getMessagesQueryKey,
  useChats,
  useMessages,
  useOpenDirect,
  useSend,
} from '@/api/generated/community/community'
import { useAuth } from '@/auth/use-auth'
import { EmptyState, ErrorState, ListSkeleton, QueryState } from '@/components/states'
import { Avatar } from '@/components/ui/avatar'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Card } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { formatTime } from '@/lib/format'
import { cn } from '@/lib/utils'
import { useI18n } from '@/i18n/use-i18n'

/** Messages are polled every 4 s (no WebSocket in the Lite scope). */
export const MESSAGES_POLL_MS = 4000
const MESSAGES_PARAMS = { limit: 100 }

/** docs/design/community.jpg — «Сообщество»: chats on the left, the open conversation on the right. */
export function CommunityPage() {
  // «Написать в чат» on the risk radar opens a direct chat and comes here with its id.
  // Clear history.state after reading it so F5 does not reopen the old chat after switching.
  const location = useLocation()
  const navigate = useNavigate()
  const { t } = useI18n()
  const initialChatId = (location.state as { chatId?: number } | null)?.chatId
  const [chatId, setChatId] = useState<number | null>(() => initialChatId ?? null)
  useEffect(() => {
    if (initialChatId !== undefined) {
      navigate(location.pathname, { replace: true, state: null })
    }
  }, [initialChatId, location.pathname, navigate])
  // Chats are polled too, so unread badges of other chats stay current.
  const query = useChats({ query: { refetchInterval: MESSAGES_POLL_MS } })

  return (
    <div className="grid grid-cols-1 gap-5 lg:grid-cols-[22rem_minmax(0,1fr)] [&>*]:min-w-0">
      {/* On phones only one pane is shown at a time: the list, or the open chat with a back button. */}
      <Card className={cn('flex flex-col gap-4', chatId !== null && 'hidden lg:flex')}>
        <h1 className="text-2xl font-bold">{t('community.title')}</h1>
        <DirectChatForm onOpen={setChatId} />
        <QueryState
          query={query}
          isEmpty={(chats) => chats.length === 0}
          empty={<EmptyState title={t('community.noChats')} description={t('community.noChatsHint')} />}
        >
          {(chats) => (
            <ul className="flex flex-col gap-2">
              {chats.map((chat) => (
                <ChatItem key={chat.id} chat={chat} active={chat.id === chatId} onOpen={() => setChatId(chat.id!)} />
              ))}
            </ul>
          )}
        </QueryState>
      </Card>

      <Card className={cn('flex min-h-[28rem] flex-col', chatId === null && 'hidden lg:flex')}>
        {chatId === null ? (
          <EmptyState title={t('community.choose')} description={t('community.chooseHint')} className="my-auto" />
        ) : (
          <Conversation
            key={chatId}
            chatId={chatId}
            title={query.data?.find((c) => c.id === chatId)?.title}
            onBack={() => setChatId(null)}
          />
        )}
      </Card>
    </div>
  )
}

function ChatItem({ chat, active, onOpen }: { chat: ChatResponse; active: boolean; onOpen: () => void }) {
  const { t } = useI18n()
  return (
    <li>
      <button
        type="button"
        onClick={onOpen}
        aria-current={active}
        className={cn(
          'flex w-full cursor-pointer items-center gap-3 rounded-card p-3 text-left',
          active ? 'bg-primary text-primary-foreground' : 'bg-surface shadow-sm hover:bg-surface-muted',
        )}
      >
        <Avatar name={chat.title ?? '?'} className={active ? 'bg-white/25' : undefined} />
        <span className="min-w-0 flex-1">
          <span className="flex items-center justify-between gap-2">
            <span className="truncate font-semibold">{chat.title}</span>
            <span className={cn('shrink-0 text-xs', active ? 'text-white/80' : 'text-muted-foreground')}>{formatTime(chat.lastMessageAt)}</span>
          </span>
          <span className={cn('block truncate text-xs', active ? 'text-white/80' : 'text-muted-foreground')}>
            {chat.lastMessage ?? t('community.noMessages')}
          </span>
        </span>
        {chat.kind === 'DIRECT' && <Badge tone={active ? 'gray' : 'violet'}>{t('community.direct')}</Badge>}
        {(chat.unread ?? 0) > 0 && !active && (
          <span
            aria-label={t('community.unread', { n: chat.unread ?? 0 })}
            className="grid min-w-6 shrink-0 place-items-center rounded-full bg-primary px-1.5 text-xs font-semibold text-primary-foreground"
          >
            {chat.unread}
          </span>
        )}
      </button>
    </li>
  )
}

/** Opens (or creates) a direct chat. There is no user directory in the API, so the user id is typed in. */
function DirectChatForm({ onOpen }: { onOpen: (chatId: number) => void }) {
  const queryClient = useQueryClient()
  const [userId, setUserId] = useState('')
  const { t } = useI18n()
  const open = useOpenDirect({
    mutation: {
      onSuccess: async (res) => {
        await queryClient.invalidateQueries({ queryKey: getChatsQueryKey() })
        setUserId('')
        if (res.chatId !== undefined) onOpen(res.chatId)
      },
    },
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    open.mutate({ data: { userId: Number(userId) } })
  }

  return (
    <form onSubmit={submit} className="flex flex-col gap-1" aria-label={t('community.directChat')}>
      <div className="flex gap-2">
        <Input
          type="number"
          min={1}
          aria-label={t('community.userId')}
          placeholder={t('community.userId')}
          className="h-10 flex-1"
          value={userId}
          onChange={(e) => setUserId(e.target.value)}
        />
        <Button type="submit" variant="soft" aria-label={t('community.startDirect')} disabled={open.isPending || userId === ''}>
          <UserPlus className="size-4" />
        </Button>
      </div>
      {open.isError && (
        <p role="alert" className="text-xs text-danger">
          {t('community.openError')}
        </p>
      )}
    </form>
  )
}

function Conversation({ chatId, title, onBack }: { chatId: number; title?: string; onBack: () => void }) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [text, setText] = useState('')
  const { t } = useI18n()
  const listRef = useRef<HTMLDivElement>(null)
  const query = useMessages(chatId, MESSAGES_PARAMS, { query: { refetchInterval: MESSAGES_POLL_MS } })
  const send = useSend({
    mutation: {
      onSuccess: async () => {
        setText('')
        await queryClient.invalidateQueries({ queryKey: getMessagesQueryKey(chatId) })
        await queryClient.invalidateQueries({ queryKey: getChatsQueryKey() })
      },
    },
  })

  const messages = query.data ? [...query.data].sort((a, b) => (a.id ?? 0) - (b.id ?? 0)) : undefined
  const lastId = messages?.at(-1)?.id
  useEffect(() => {
    const el = listRef.current
    if (el) el.scrollTop = el.scrollHeight
  }, [lastId])

  const submit = (e: FormEvent) => {
    e.preventDefault()
    const body = text.trim()
    if (body) send.mutate({ chatId, data: { body } })
  }

  return (
    <>
      <header className="mb-3 flex items-center gap-3 border-b border-border pb-3">
        <Button variant="ghost" size="icon" className="lg:hidden" aria-label={t('community.backToList')} onClick={onBack}>
          <ArrowLeft className="size-5" />
        </Button>
        <Avatar name={title ?? '?'} />
        <h2 className="truncate text-lg font-semibold">{title ?? t('community.chat')}</h2>
      </header>

      <div ref={listRef} className="flex max-h-[60vh] min-h-64 flex-1 flex-col gap-3 overflow-y-auto" aria-live="polite">
        {query.isPending ? (
          <ListSkeleton rows={3} />
        ) : query.isError || !messages ? (
          <ErrorState onRetry={() => query.refetch()} />
        ) : messages.length === 0 ? (
          <EmptyState title={t('community.noMessages')} description={t('community.writeFirst')} />
        ) : (
          messages.map((m) => <Bubble key={m.id} message={m} mine={m.authorId === user?.id} />)
        )}
      </div>

      <form onSubmit={submit} className="mt-3 flex gap-2" aria-label={t('community.newMessage')}>
        <Input
          aria-label={t('community.message')}
          placeholder={t('community.messageHint')}
          className="h-11 flex-1"
          value={text}
          maxLength={2000}
          onChange={(e) => setText(e.target.value)}
        />
        <Button type="submit" size="icon" aria-label={t('action.send')} disabled={send.isPending || !text.trim()}>
          <Send className="size-4" />
        </Button>
      </form>
      {send.isError && (
        <p role="alert" className="mt-1 text-xs text-danger">
          {t('community.sendError')}
        </p>
      )}
    </>
  )
}

function Bubble({ message, mine }: { message: MessageResponse; mine: boolean }) {
  return (
    <div className={cn('flex max-w-[85%] flex-col gap-1 rounded-card px-4 py-2', mine ? 'self-end bg-primary-soft' : 'self-start bg-surface shadow-sm')}>
      {!mine && <span className="text-sm font-semibold text-primary">{message.authorName}</span>}
      <p className="text-sm break-words whitespace-pre-wrap">{message.body}</p>
      <span className="self-end text-xs text-muted-foreground">{formatTime(message.createdAt)}</span>
    </div>
  )
}
