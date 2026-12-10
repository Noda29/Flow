package app.flow.identity.domain;

import java.time.Instant;

class AdminTest extends UserContractTest<Admin> {

    @Override
    protected Admin create(String email, String passwordHash, String fullName, Instant createdAt) {
        return new Admin(email, passwordHash, fullName, createdAt);
    }

    @Override
    protected Role expectedRole() {
        return Role.ADMIN;
    }
}
