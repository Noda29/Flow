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

/** Classroom, e.g. "209". Capacity is optional ({@code null} = unknown). */
@Entity
@Table(name = "rooms")
public class Room {

    static final int CODE_MAX_LENGTH = 20;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = CODE_MAX_LENGTH)
    private String code;

    @Column(name = "capacity")
    private Integer capacity;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected Room() {}

    public Room(String code, Integer capacity, Instant createdAt) {
        this.code = requireText(code, "code", CODE_MAX_LENGTH);
        this.capacity = requireValidCapacity(capacity);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /** Replaces code and capacity together; both are validated before anything changes. */
    public void update(String newCode, Integer newCapacity) {
        String code = requireText(newCode, "code", CODE_MAX_LENGTH);
        this.capacity = requireValidCapacity(newCapacity);
        this.code = code;
    }

    /** Pass {@code null} if the capacity is unknown. */
    public void changeCapacity(Integer newCapacity) {
        this.capacity = requireValidCapacity(newCapacity);
    }

    /** Unknown capacity never blocks: we cannot prove the group does not fit. */
    public boolean canHost(int people) {
        return capacity == null || people <= capacity;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Integer getCapacity() {
        return capacity;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static Integer requireValidCapacity(Integer capacity) {
        if (capacity != null && capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        return capacity;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Room other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Room.class.hashCode();
    }

    @Override
    public String toString() {
        return "Room{id=" + id + ", code=" + code + "}";
    }
}
