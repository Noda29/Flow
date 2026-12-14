import { fireEvent, screen } from '@testing-library/react'
import type { NoteResponse, PageResponseNoteSummaryResponse } from '@/api/generated/model'
import { mutationResult, queryResult, renderScreen } from '@/test/render'
import { NotesPage } from './notes-page'

let list = queryResult<PageResponseNoteSummaryResponse>({ isPending: true })
const useNotes = vi.fn((_params?: unknown) => list)
const create = mutationResult()
const update = mutationResult()
const remove = mutationResult()
let note = queryResult<NoteResponse>({ isPending: true })
vi.mock('@/api/generated/notes/notes', () => ({
  useNotes: (params: unknown) => useNotes(params),
  useGetNote: () => note,
  useCreateNote: () => create,
  useUpdateNote: () => update,
  useDeleteNote: () => remove,
  getNotesQueryKey: () => ['/api/notes'],
  getGetNoteQueryKey: (id: number) => [`/api/notes/${id}`],
}))

describe('NotesPage', () => {
  beforeEach(() => {
    create.mutate.mockClear()
    update.mutate.mockClear()
    remove.mutate.mockClear()
  })

  it('should_show_skeleton_when_notes_are_loading', () => {
    list = queryResult({ isPending: true })
    renderScreen(<NotesPage />)
    expect(screen.getByRole('status', { name: 'Загрузка' })).toBeInTheDocument()
  })

  it('should_show_retry_when_request_failed', () => {
    list = queryResult({ isError: true })
    renderScreen(<NotesPage />)
    expect(screen.getByRole('button', { name: 'Повторить' })).toBeInTheDocument()
  })

  it('should_show_empty_state_when_there_are_no_notes', () => {
    list = queryResult({ data: { items: [] } })
    renderScreen(<NotesPage />)
    expect(screen.getByText('Заметок пока нет')).toBeInTheDocument()
  })

  it('should_create_note_when_form_is_submitted', () => {
    list = queryResult({ data: { items: [] } })
    renderScreen(<NotesPage />)
    fireEvent.click(screen.getByRole('button', { name: /Новая заметка/ }))
    fireEvent.change(screen.getByLabelText('Заголовок'), { target: { value: ' Идея ' } })
    fireEvent.change(screen.getByLabelText('Текст'), { target: { value: 'Карта прогресса' } })
    fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }))
    expect(create.mutate).toHaveBeenCalledWith({ data: { title: 'Идея', content: 'Карта прогресса' } })
  })

  it('should_update_and_delete_note_when_existing_note_is_opened', () => {
    list = queryResult({ data: { items: [{ id: 3, title: 'Структура диплома', preview: 'План работы' }] } })
    note = queryResult({ data: { id: 3, title: 'Структура диплома', content: 'План работы' } })
    renderScreen(<NotesPage />)
    expect(screen.getByText('План работы')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /Структура диплома/ }))
    fireEvent.change(screen.getByLabelText('Текст'), { target: { value: 'Новый план' } })
    fireEvent.click(screen.getByRole('button', { name: 'Сохранить' }))
    expect(update.mutate).toHaveBeenCalledWith({ noteId: 3, data: { title: 'Структура диплома', content: 'Новый план' } })

    fireEvent.click(screen.getByRole('button', { name: 'Удалить заметку' }))
    expect(remove.mutate).not.toHaveBeenCalled() // needs the second click
    fireEvent.click(screen.getByRole('button', { name: 'Точно удалить?' }))
    expect(remove.mutate).toHaveBeenCalledWith({ noteId: 3 })
  })
})
