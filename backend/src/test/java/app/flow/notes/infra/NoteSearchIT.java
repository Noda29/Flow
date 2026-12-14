package app.flow.notes.infra;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import app.flow.notes.domain.NoteSearch;
import app.flow.notes.domain.NoteSummary;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class NoteSearchIT {

    private final NoteSearch search;
    private final JdbcClient jdbc;

    private long anna;
    private long boris;

    @Autowired
    NoteSearchIT(NoteSearch search, JdbcClient jdbc) {
        this.search = search;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = jdbc.sql("insert into study_groups (code) values ('D-23-2') returning id")
                .query(Long.class)
                .single();
        anna = student("anna@flow.kg", group);
        boris = student("boris@flow.kg", group);
        note(anna, "Типографика: кегль", "Кегль измеряется в пунктах", "2026-05-01T10:00:00Z");
        note(anna, "Скидка 100%", "Купить шрифты со скидкой", "2026-05-03T10:00:00Z");
        note(anna, "Список дел", null, "2026-05-02T10:00:00Z");
        note(boris, "Кегль Бориса", "чужая заметка", "2026-05-04T10:00:00Z");
    }

    @Test
    void should_listOwnNotesRecentlyEditedFirst_when_noQuery() {
        List<NoteSummary> found = search.find(anna, null, null, 0, 10);

        assertThat(found)
                .extracting(NoteSummary::title)
                .containsExactly("Скидка 100%", "Список дел", "Типографика: кегль");
        assertThat(search.count(anna, " ", null)).isEqualTo(3);
    }

    @Test
    void should_findSubstringInTitleOrContentIgnoringCase_when_queried() {
        assertThat(search.find(anna, "КЕГЛЬ", null, 0, 10))
                .extracting(NoteSummary::title)
                .containsExactly("Типографика: кегль");
        assertThat(search.find(anna, "шрифты", null, 0, 10))
                .extracting(NoteSummary::title)
                .containsExactly("Скидка 100%");
    }

    @Test
    void should_treatPercentAsText_when_queried() {
        assertThat(search.find(anna, "100%", null, 0, 10))
                .extracting(NoteSummary::title)
                .containsExactly("Скидка 100%");
        assertThat(search.find(anna, "%", null, 0, 10)).hasSize(1);
        assertThat(search.count(anna, "_", null)).isZero();
    }

    @Test
    void should_pageResults_when_moreThanPageSize() {
        assertThat(search.find(anna, null, null, 1, 2))
                .extracting(NoteSummary::title)
                .containsExactly("Типографика: кегль");
    }

    @Test
    void should_listPinnedFirstThenRecent_when_pinned() {
        pin("Список дел");

        assertThat(search.find(anna, null, null, 0, 10))
                .extracting(NoteSummary::title)
                .containsExactly("Список дел", "Скидка 100%", "Типографика: кегль");
        assertThat(search.find(anna, null, null, 0, 10).get(0).pinned()).isTrue();
    }

    @Test
    void should_filterByTagAndExposeTags_when_tagGiven() {
        tag("Типографика: кегль", "ux", "шрифты");
        tag("Скидка 100%", "шрифты");
        tag("Кегль Бориса", "шрифты");

        List<NoteSummary> found = search.find(anna, null, "шрифты", 0, 10);

        assertThat(found).extracting(NoteSummary::title).containsExactly("Скидка 100%", "Типографика: кегль");
        assertThat(found.get(1).tags()).containsExactly("ux", "шрифты");
        assertThat(found.get(0).tags()).containsExactly("шрифты");
        assertThat(search.count(anna, null, "шрифты")).isEqualTo(2);
        assertThat(search.find(anna, null, "ux", 0, 10)).hasSize(1);
        assertThat(search.find(anna, null, "нет", 0, 10)).isEmpty();
        assertThat(search.find(anna, "кегль", "шрифты", 0, 10)).hasSize(1);
        assertThat(search.find(anna, "скидка", "ux", 0, 10)).isEmpty();
    }

    @Test
    void should_returnEmptyTags_when_untagged() {
        assertThat(search.find(anna, "дел", null, 0, 10).get(0).tags()).isEmpty();
    }

    private void pin(String title) {
        jdbc.sql("update notes set pinned = true where title = :t")
                .param("t", title)
                .update();
    }

    private void tag(String title, String... tags) {
        for (String tag : tags) {
            jdbc.sql("insert into note_tags (note_id, tag) select id, :tag from notes where title = :t")
                    .param("tag", tag)
                    .param("t", title)
                    .update();
        }
    }

    private long student(String email, long group) {
        return jdbc.sql("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', :e, 'x', 'Студент', :g) returning id")
                .param("e", email)
                .param("g", group)
                .query(Long.class)
                .single();
    }

    private void note(long owner, String title, String content, String updatedAt) {
        long id = jdbc.sql("insert into notes (owner_id, title, content) values (:o, :t, :c) returning id")
                .param("o", owner)
                .param("t", title)
                .param("c", content)
                .query(Long.class)
                .single();
        // The trigger sets updated_at on UPDATE to now(); disable it for this test row to place a known time.
        jdbc.sql("alter table notes disable trigger trg_set_updated_at").update();
        jdbc.sql("update notes set updated_at = cast(:u as timestamptz) where id = :id")
                .param("u", updatedAt)
                .param("id", id)
                .update();
        jdbc.sql("alter table notes enable trigger trg_set_updated_at").update();
    }
}
