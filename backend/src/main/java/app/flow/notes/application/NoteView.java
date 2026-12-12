package app.flow.notes.application;

import app.flow.notes.domain.Note;
import java.time.Instant;

public record NoteView(Long id, String title, String content, Long courseId, Instant createdAt) {

    static NoteView of(Note n) {
        return new NoteView(n.getId(), n.getTitle(), n.getContent(), n.getCourseOfferingId(), n.getCreatedAt());
    }
}
