package app.flow.learning.infra;

import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaRoomRepository extends JpaRepository<Room, Long>, RoomRepository {

    @Override
    default List<Room> findPage(int page, int size) {
        return findAll(PageRequest.of(page, size, Sort.by("code"))).getContent();
    }

    @Override
    boolean existsByCode(String code);

    @Override
    boolean existsByCodeAndIdNot(String code, Long id);
}
