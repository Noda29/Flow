package app.flow.learning.domain;

import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** Academic subject, e.g. "Типографика". */
@Entity
@Table(name = "subjects")
public class Subject {

    static final int NAME_MAX_LENGTH = 150;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected Subject() {}

    public Subject(String name, Instant createdAt) {
        this.name = requireText(name, "name", NAME_MAX_LENGTH);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public void rename(String newName) {
        this.name = requireText(newName, "name", NAME_MAX_LENGTH);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Subject other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Subject.class.hashCode();
    }

    @Override
    public String toString() {
        return "Subject{id=" + id + ", name=" + name + "}";
    }
}
