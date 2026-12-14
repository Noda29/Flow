package app.flow.identity.infra;

import app.flow.identity.application.UserAdminService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Solves the bootstrap problem: only an admin can create users, so the first admin comes from environment variables.
 * Runs on every startup, but creates the admin only while no account with role ADMIN exists, so it works no matter
 * which other runners (e.g. the demo seeder) have already added users.
 */
@Component
@EnableConfigurationProperties(AdminBootstrapProperties.class)
class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final AdminBootstrapProperties properties;
    private final UserAdminService userAdminService;

    AdminBootstrapRunner(AdminBootstrapProperties properties, UserAdminService userAdminService) {
        this.properties = properties;
        this.userAdminService = userAdminService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (properties.isPartiallyConfigured()) {
            log.warn("Initial admin skipped: set both FLOW_ADMIN_EMAIL and FLOW_ADMIN_PASSWORD");
            return;
        }
        if (!properties.isConfigured()) {
            log.debug("Initial admin not configured");
            return;
        }
        if (userAdminService.createInitialAdmin(properties.email(), properties.password())) {
            log.info("Initial admin created");
        } else {
            log.info("Initial admin skipped: an administrator already exists or the email is taken");
        }
    }
}
