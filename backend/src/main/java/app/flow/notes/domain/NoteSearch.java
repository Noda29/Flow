package app.flow.notes.domain;

import java.util.List;

/** Read side of notes (native SQL with a trigram index in {@code notes.infra}). */
public interface NoteSearch {

    /** The owner's notes, recently edited first; {@code text} (optional) must occur in the title or content. */
    List<NoteSummary> find(Long ownerId, String text, int page, int size);

    long count(Long ownerId, String text);
}
