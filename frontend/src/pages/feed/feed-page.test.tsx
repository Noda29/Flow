import { fireEvent, screen } from '@testing-library/react'
import type { AuthorResponse, PageResponseFeedPostResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { FeedPage } from './feed-page'

vi.mock('@/auth/use-auth', () => ({ useAuth: () => ({ user: { id: 1 } }) }))

let feed = queryResult<PageResponseFeedPostResponse>({ isPending: true })
let authors = queryResult<AuthorResponse[]>({ data: [] })
const useFeed = vi.fn((_params?: unknown) => feed)
const like = mutationResult()
const unlike = mutationResult()
const follow = mutationResult()
const publish = mutationResult()
vi.mock('@/api/generated/feed/feed', () => ({
  useFeed: (params: unknown) => useFeed(params),
  useRecommendations: () => authors,
  useLike: () => like,
  useUnlike: () => unlike,
  useFollow: () => follow,
  usePublish: () => publish,
  useDeletePost: () => mutationResult(),
  getFeedQueryKey: () => ['/api/feed'],
  getRecommendationsQueryKey: () => ['/api/feed/recommendations'],
}))

describe('FeedPage', () => {
  beforeEach(() => {
    for (const m of [like, unlike, follow, publish]) m.mutate.mockClear()
    authors = queryResult({ data: [] })
  })

  it('should_show_skeleton_when_feed_is_loading', () => {
    feed = queryResult({ isPending: true })
    renderScreen(<FeedPage />)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
  })

  it('should_show_retry_when_feed_failed_to_load', () => {
    feed = queryResult({ isError: true })
    renderScreen(<FeedPage />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_empty_state_and_switch_scope_when_following_tab_is_selected', () => {
    feed = queryResult({ data: { items: [] } })
    renderScreen(<FeedPage />)
    expect(screen.getByText('Постов пока нет')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Подписки' }))
    expect(useFeed).toHaveBeenLastCalledWith(expect.objectContaining({ scope: 'FOLLOWING' }))
    expect(screen.getByText('В подписках пока тихо')).toBeInTheDocument()
  })

  it('should_like_or_unlike_post_depending_on_current_state', () => {
    feed = queryResult({
      data: {
        items: [
          { id: 10, authorId: 2, authorName: 'Азамат', body: 'Новый проект', likes: 3, likedByMe: false },
          { id: 11, authorId: 3, authorName: 'Гузель', body: 'Хакатон', likes: 8, likedByMe: true },
        ],
      },
    })
    renderScreen(<FeedPage />)
    fireEvent.click(screen.getByRole('button', { name: 'Поставить лайк' }))
    expect(like.mutate).toHaveBeenCalledWith({ postId: 10 })
    fireEvent.click(screen.getByRole('button', { name: 'Убрать лайк' }))
    expect(unlike.mutate).toHaveBeenCalledWith({ postId: 11 })
    // only the author sees the delete button, and nobody here is user 1
    expect(screen.queryByRole('button', { name: 'Удалить пост' })).not.toBeInTheDocument()
  })

  it('should_publish_trimmed_text_when_composer_is_submitted', () => {
    feed = queryResult({ data: { items: [] } })
    renderScreen(<FeedPage />)
    expect(screen.getByRole('button', { name: 'Опубликовать' })).toBeDisabled()
    fireEvent.change(screen.getByLabelText('Текст поста'), { target: { value: '  Привет, кампус!  ' } })
    fireEvent.click(screen.getByRole('button', { name: 'Опубликовать' }))
    expect(publish.mutate).toHaveBeenCalledWith({ data: { body: 'Привет, кампус!' } })
  })

  it('should_follow_author_when_recommendation_is_clicked', () => {
    feed = queryResult({ data: { items: [] } })
    authors = queryResult({ data: [{ id: 42, fullName: 'Илья Петров' }] })
    renderScreen(<FeedPage />)
    fireEvent.click(screen.getByRole('button', { name: 'Подписаться' }))
    expect(follow.mutate).toHaveBeenCalledWith({ authorId: 42 })
  })
})
