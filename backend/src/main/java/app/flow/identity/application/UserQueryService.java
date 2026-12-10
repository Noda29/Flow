package app.flow.identity.application;

import app.flow.identity.domain.UserRepository;
import app.flow.shared.error.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only user queries. */
@Service
public class UserQueryService {

    private final UserRepository users;

    public UserQueryService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public UserView getById(Long id) {
        return users.findById(id)
                .map(UserView::of)
                .orElseThrow(() -> new NotFoundException("Пользователь " + id + " не найден"));
    }
}
