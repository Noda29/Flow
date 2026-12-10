package app.flow.identity.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Instant;

/** System administrator. Has no subtype-specific columns. */
@Entity
@DiscriminatorValue("ADMIN")
public class Admin extends User {

    /** For Hibernate only. */
    protected Admin() {}

    public Admin(String email, String passwordHash, String fullName, Instant createdAt) {
        super(email, passwordHash, fullName, createdAt);
    }

    @Override
    public Role role() {
        return Role.ADMIN;
    }
}
