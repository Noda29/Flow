package app.flow.learning.domain;

import java.util.List;
import java.util.Optional;

/** Domain port for rooms. */
public interface RoomRepository {

    <R extends Room> R save(R room);

    Optional<Room> findById(Long id);

    /** Rooms ordered by code. */
    List<Room> findPage(int page, int size);

    long count();

    boolean existsByCode(String code);
}
