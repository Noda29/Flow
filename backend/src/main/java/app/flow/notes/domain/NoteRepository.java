package app.flow.notes.domain;

import java.util.Optional;

/** Domain port for writing notes; Spring Data in {@code notes.infra}. */
public interface NoteRepository {

    <N extends Note> N save(N note);

    Optional<Note> findById(Long id);

    void delete(Note note);
}
