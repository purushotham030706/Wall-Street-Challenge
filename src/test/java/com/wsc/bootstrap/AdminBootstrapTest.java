package com.wsc.bootstrap;

import com.wsc.security.PasswordHasher;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AdminBootstrapTest {

    @Test
    void loadsAndHashesPasswordWithoutRetainingPlaintext() {
        String secret = "Sup3rS3cret!Admin";
        Map<String, String> env = Map.of(
                AdminBootstrap.ENV_ADMIN_USERNAME, "root_admin",
                AdminBootstrap.ENV_ADMIN_EMAIL, "admin@wsc.local",
                AdminBootstrap.ENV_ADMIN_PASSWORD, secret
        );
        AdminBootstrap bootstrap = new AdminBootstrap(env::get);
        AdminBootstrap.Credentials creds = bootstrap.loadCredentialsFromEnv();

        assertTrue(creds.passwordHash().startsWith("$2"));
        assertTrue(PasswordHasher.verify(secret, creds.passwordHash()));
        assertFalse(creds.toString().contains(secret));
        assertFalse(creds.toString().contains(creds.passwordHash()));
    }

    @Test
    void rejectsMissingOrTooShortPassword() {
        Map<String, String> shortEnv = Map.of(
                AdminBootstrap.ENV_ADMIN_EMAIL, "admin@wsc.local",
                AdminBootstrap.ENV_ADMIN_PASSWORD, "short"
        );
        AdminBootstrap bootstrap = new AdminBootstrap(shortEnv::get);
        assertThrows(IllegalArgumentException.class, bootstrap::loadCredentialsFromEnv);
    }
}
