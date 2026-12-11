package app.flow.learning.infra;

import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaSubjectRepository extends JpaRepository<Subject, Long>, SubjectRepository {

    @Override
    default List<Subject> findPage(int page, int size) {
        return findAll(PageRequest.of(page, size, Sort.by("name"))).getContent();
    }

    @Override
    boolean existsByName(String name);

    @Override
    boolean existsByNameAndIdNot(String name, Long id);
}
