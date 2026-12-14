import { useQueryClient } from '@tanstack/react-query'
import { Heart, MessageCircle, Trash2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import type { AuthorResponse, FeedPostResponse, FeedScope } from '@/api/generated/model'
import {
  getFeedQueryKey,
  getListCommentsQueryKey,
  getRecommendationsQueryKey,
  useAddComment,
  useDeleteComment,
  useDeletePost,
  useFeed,
  useFollow,
  useListComments,
  useLike,
  usePublish,
  useRecommendations,
  useUnlike,
} from '@/api/generated/feed/feed'
import { useAuth } from '@/auth/use-auth'
import { CONTROL_CLASS } from '@/components/form-field'
import { EmptyState, QueryState } from '@/components/states'
import { Avatar } from '@/components/ui/avatar'
import { Button } from '@/components/ui/button'
import { Card, CardHeader } from '@/components/ui/card'
import { formatDayMonth, formatTime } from '@/lib/format'
import { cn } from '@/lib/utils'

const SCOPES: { id: FeedScope; label: string }[] = [
  { id: 'ALL', label: 'Все' },
  { id: 'FOLLOWING', label: 'Подписки' },
]

/** docs/design/feed.jpg — «Лента»: text posts only (no media, polls or reposts in the Lite scope). */
export function FeedPage() {
  const [scope, setScope] = useState<FeedScope>('ALL')
  const query = useFeed({ scope, page: 0, size: 30 })

  return (
    <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1fr)_20rem] [&>*]:min-w-0">
      <div className="flex flex-col gap-4">
        <Card className="flex flex-col gap-3">
          <h1 className="text-2xl font-bold">Лента</h1>
          <div role="group" aria-label="Что показывать" className="flex gap-2">
            {SCOPES.map((s) => (
              <Button key={s.id} size="sm" variant={s.id === scope ? 'primary' : 'outline'} aria-pressed={s.id === scope} onClick={() => setScope(s.id)}>
                {s.label}
              </Button>
            ))}
          </div>
        </Card>

        <PostComposer />

        <QueryState
          query={query}
          isEmpty={(page) => (page.items ?? []).length === 0}
          empty={
            <Card>
              <EmptyState
                title={scope === 'FOLLOWING' ? 'В подписках пока тихо' : 'Постов пока нет'}
                description={scope === 'FOLLOWING' ? 'Подпишитесь на авторов справа или откройте «Все».' : 'Опубликуйте первый пост.'}
              />
            </Card>
          }
        >
          {(page) => (
            <ul className="flex flex-col gap-4">
              {(page.items ?? []).map((post) => (
                <PostCard key={post.id} post={post} />
              ))}
            </ul>
          )}
        </QueryState>
      </div>

      <Recommendations />
    </div>
  )
}

function PostComposer() {
  const queryClient = useQueryClient()
  const [body, setBody] = useState('')
  const publish = usePublish({
    mutation: {
      onSuccess: async () => {
        setBody('')
        await queryClient.invalidateQueries({ queryKey: getFeedQueryKey() })
      },
    },
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    if (body.trim()) publish.mutate({ data: { body: body.trim() } })
  }

  return (
    <Card>
      <form onSubmit={submit} className="flex flex-col gap-3" aria-label="Новый пост">
        <textarea
          aria-label="Текст поста"
          className={CONTROL_CLASS}
          rows={3}
          maxLength={2000}
          placeholder="Поделитесь новостью, проектом или идеей…"
          value={body}
          onChange={(e) => setBody(e.target.value)}
        />
        {publish.isError && (
          <p role="alert" className="text-sm text-danger">
            Не удалось опубликовать пост
          </p>
        )}
        <div className="flex justify-end">
          <Button type="submit" disabled={publish.isPending || !body.trim()}>
            Опубликовать
          </Button>
        </div>
      </form>
    </Card>
  )
}

function PostCard({ post }: { post: FeedPostResponse }) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const refresh = () => queryClient.invalidateQueries({ queryKey: getFeedQueryKey() })
  const like = useLike({ mutation: { onSuccess: refresh } })
  const unlike = useUnlike({ mutation: { onSuccess: refresh } })
  const remove = useDeletePost({ mutation: { onSuccess: refresh } })
  const busy = like.isPending || unlike.isPending
  const [commentsOpen, setCommentsOpen] = useState(false)
  const created = post.createdAt ? `${formatDayMonth(post.createdAt)}, ${formatTime(post.createdAt)}` : ''

  return (
    <li>
      <Card className="flex flex-col gap-3">
        <div className="flex items-center gap-3">
          <Avatar name={post.authorName ?? '?'} />
          <div className="min-w-0 flex-1">
            <p className="font-semibold">{post.authorName}</p>
            <p className="text-xs text-muted-foreground">{created}</p>
          </div>
          {post.authorId === user?.id && (
            <Button variant="ghost" size="icon" aria-label="Удалить пост" disabled={remove.isPending} onClick={() => remove.mutate({ postId: post.id! })}>
              <Trash2 className="size-4" />
            </Button>
          )}
        </div>
        <p className="text-sm break-words whitespace-pre-wrap">{post.body}</p>
        <div className="flex gap-1">
          <Button
            variant="ghost"
            size="sm"
            aria-pressed={post.likedByMe}
            aria-label={post.likedByMe ? 'Убрать лайк' : 'Поставить лайк'}
            disabled={busy}
            onClick={() => (post.likedByMe ? unlike : like).mutate({ postId: post.id! })}
          >
            <Heart className={cn('size-4', post.likedByMe && 'fill-danger text-danger')} aria-hidden />
            {post.likes ?? 0}
          </Button>
          <Button
            variant="ghost"
            size="sm"
            aria-expanded={commentsOpen}
            aria-label={`Комментарии: ${post.comments ?? 0}`}
            onClick={() => setCommentsOpen((v) => !v)}
          >
            <MessageCircle className="size-4" aria-hidden />
            {post.comments ?? 0}
          </Button>
        </div>
        {commentsOpen && <Comments postId={post.id!} postAuthorId={post.authorId} />}
      </Card>
    </li>
  )
}

const COMMENTS_PARAMS = { page: 0, size: 50 }

/** Flat comments under a post: loaded only when the panel is opened. Author of the comment or of the post may delete. */
function Comments({ postId, postAuthorId }: { postId: number; postAuthorId?: number }) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [text, setText] = useState('')
  const query = useListComments(postId, COMMENTS_PARAMS)
  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: getListCommentsQueryKey(postId) })
    await queryClient.invalidateQueries({ queryKey: getFeedQueryKey() }) // the counter lives in the post
  }
  const add = useAddComment({
    mutation: {
      onSuccess: async () => {
        setText('')
        await refresh()
      },
    },
  })
  const remove = useDeleteComment({ mutation: { onSuccess: refresh } })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    if (text.trim()) add.mutate({ postId, data: { text: text.trim() } })
  }

  return (
    <section aria-label="Комментарии" className="flex flex-col gap-3 border-t border-border pt-3">
      <QueryState
        query={query}
        isEmpty={(page) => (page.items ?? []).length === 0}
        empty={<EmptyState title="Комментариев пока нет" className="py-3" />}
      >
        {(page) => (
          <ul className="flex flex-col gap-2">
            {(page.items ?? []).map((c) => (
              <li key={c.id} className="flex items-start gap-2 text-sm">
                <Avatar name={c.authorName ?? '?'} className="size-7 text-xs" />
                <p className="min-w-0 flex-1 break-words">
                  <span className="font-semibold">{c.authorName}</span> {c.body}
                </p>
                {(c.authorId === user?.id || postAuthorId === user?.id) && (
                  <Button variant="ghost" size="icon" className="size-7" aria-label="Удалить комментарий" disabled={remove.isPending} onClick={() => remove.mutate({ commentId: c.id! })}>
                    <Trash2 className="size-3.5" />
                  </Button>
                )}
              </li>
            ))}
          </ul>
        )}
      </QueryState>
      <form onSubmit={submit} className="flex gap-2" aria-label="Новый комментарий">
        <input
          aria-label="Комментарий"
          className={`${CONTROL_CLASS} h-9 min-w-0 flex-1 py-0`}
          maxLength={1000}
          placeholder="Написать комментарий"
          value={text}
          onChange={(e) => setText(e.target.value)}
        />
        <Button type="submit" size="sm" disabled={add.isPending || !text.trim()}>
          Отправить
        </Button>
      </form>
      {(add.isError || remove.isError) && (
        <p role="alert" className="text-xs text-danger">
          Не удалось выполнить действие
        </p>
      )}
    </section>
  )
}

function Recommendations() {
  const query = useRecommendations({ mode: 'SAME_GROUP', limit: 5 })
  return (
    <aside>
      <Card>
        <CardHeader title="Рекомендуемые авторы" />
        <QueryState
          query={query}
          isEmpty={(authors) => authors.length === 0}
          empty={<EmptyState title="Пока нет рекомендаций" />}
        >
          {(authors) => (
            <ul className="flex flex-col gap-3">
              {authors.map((a) => (
                <AuthorRow key={a.id} author={a} />
              ))}
            </ul>
          )}
        </QueryState>
      </Card>
    </aside>
  )
}

function AuthorRow({ author }: { author: AuthorResponse }) {
  const queryClient = useQueryClient()
  const follow = useFollow({
    mutation: {
      onSuccess: async () => {
        await queryClient.invalidateQueries({ queryKey: getRecommendationsQueryKey() })
        await queryClient.invalidateQueries({ queryKey: getFeedQueryKey() })
      },
    },
  })

  return (
    <li className="flex items-center gap-3">
      <Avatar name={author.fullName ?? '?'} />
      <span className="min-w-0 flex-1 text-sm font-medium break-words">{author.fullName}</span>
      <Button size="sm" variant="soft" disabled={follow.isPending} onClick={() => follow.mutate({ authorId: author.id! })}>
        Подписаться
      </Button>
    </li>
  )
}
