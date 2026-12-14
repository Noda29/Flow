package app.flow.notes.application;

import app.flow.notes.domain.Note;
import java.time.Instant;
import java.util.List;

public record NoteView(
        Long id, String title, String content, Long courseId, boolean pinned, List<String> tags, Instant createdAt) {

    static NoteView of(Note n) {
        return new NoteView(
                n.getId(),
                n.getTitle(),
                n.getContent(),
                n.getCourseOfferingId(),
                n.isPinned(),
                List.copyOf(n.getTags()),
                n.getCreatedAt());
    }
}
