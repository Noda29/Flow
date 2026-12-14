package app.flow.notes.application;

import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.learning.application.CourseQueryService;
import app.flow.learning.application.CourseView;
import app.flow.notes.domain.Note;
import app.flow.notes.domain.NoteRepository;
import app.flow.notes.domain.NoteSearch;
import app.flow.notes.domain.NoteSummary;
import app.flow.notes.domain.NoteTags;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.util.Collection;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Personal notes. Only the owner ever sees a note; others get 404 (its existence is not revealed). */
@Service
public class NoteService {

    private final NoteRepository notes;
    private final NoteSearch search;
    private final UserQueryService users;
    private final CourseQueryService courses;
    private final Clock clock;

    public NoteService(
            NoteRepository notes, NoteSearch search, UserQueryService users, CourseQueryService courses, Clock clock) {
        this.notes = notes;
        this.search = search;
        this.users = users;
        this.courses = courses;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<NoteSummary> list(Long ownerId, String text, String tag, int page, int size) {
        String normalizedTag = tag == null || tag.isBlank() ? null : NoteTags.normalizeTag(tag);
        return new PageResult<>(
                search.find(ownerId, text, normalizedTag, page, size),
                page,
                size,
                search.count(ownerId, text, normalizedTag));
    }

    @Transactional(readOnly = true)
    public NoteView get(Long ownerId, Long noteId) {
        return NoteView.of(requireOwn(ownerId, noteId));
    }

    @Transactional
    public NoteView create(
            Long ownerId, String title, String content, Long courseId, boolean pinned, Collection<String> tags) {
        requireCourseOf(ownerId, courseId);
        return NoteView.of(notes.save(new Note(ownerId, title, content, courseId, pinned, tags, clock.instant())));
    }

    @Transactional
    public NoteView update(
            Long ownerId,
            Long noteId,
            String title,
            String content,
            Long courseId,
            boolean pinned,
            Collection<String> tags) {
        Note note = requireOwn(ownerId, noteId);
        requireCourseOf(ownerId, courseId);
        note.edit(title, content, courseId, pinned, tags);
        return NoteView.of(note);
    }

    @Transactional
    public void delete(Long ownerId, Long noteId) {
        notes.delete(requireOwn(ownerId, noteId));
    }

    private Note requireOwn(Long ownerId, Long noteId) {
        return notes.findById(noteId)
                .filter(n -> n.isOwnedBy(ownerId))
                .orElseThrow(() -> new NotFoundException("Заметка " + noteId + " не найдена"));
    }

    // A note may only point to a course the user studies (their group) or teaches.
    private void requireCourseOf(Long userId, Long courseId) {
        if (courseId == null) {
            return;
        }
        CourseView course = courses.getById(courseId);
        UserView user = users.getById(userId);
        boolean own = course.teacherId().equals(userId) || course.groupId().equals(user.groupId());
        if (!own) {
            throw new ForbiddenException("Курс " + courseId + " не ваш");
        }
    }
}
