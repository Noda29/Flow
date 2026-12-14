package app.flow.notes.domain;

import java.util.List;

/** Read side of notes (native SQL with a trigram index in {@code notes.infra}). */
public interface NoteSearch {

    /** The owner's notes, pinned first then recently edited; optional {@code text} must occur in the title or content, optional {@code tag} (normalized) must be on the note. */
    List<NoteSummary> find(Long ownerId, String text, String tag, int page, int size);

    long count(Long ownerId, String text, String tag);
}
