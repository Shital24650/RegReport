package com.regreport.txn.security;

import com.regreport.txn.domain.*;
import org.junit.jupiter.api.Test;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    @Test
    void generatedTokenCanBeParsedWithSameSigningKey() {
        String secret = Base64.getEncoder().encodeToString(new byte[32]);
        JwtService service = new JwtService(new JwtProperties(secret, 900));
        AppUser user = new AppUser("analyst", "$2a$10$not-a-real-hash", Role.ANALYST);
        String token = service.generateToken(user);
        assertEquals("analyst", service.extractUsername(token));
        assertEquals("ANALYST", service.extractRole(token));
    }

    @Test
    void rejectsMissingSigningSecretAtStartup() {
        assertThrows(IllegalStateException.class, () -> new JwtService(new JwtProperties("", 900)));
    }
}
