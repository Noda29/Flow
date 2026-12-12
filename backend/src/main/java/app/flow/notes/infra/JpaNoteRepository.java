package app.flow.notes.infra;

import app.flow.notes.domain.Note;
import app.flow.notes.domain.NoteRepository;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaNoteRepository extends JpaRepository<Note, Long>, NoteRepository {}
