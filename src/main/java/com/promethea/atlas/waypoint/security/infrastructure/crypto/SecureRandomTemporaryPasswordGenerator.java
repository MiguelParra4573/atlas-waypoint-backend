package com.promethea.atlas.waypoint.security.infrastructure.crypto;

import com.promethea.atlas.waypoint.security.application.TemporaryPasswordGenerator;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Component;

@Component
public class SecureRandomTemporaryPasswordGenerator implements TemporaryPasswordGenerator {
    private static final int BYTES = 12;
    private final SecureRandom secureRandom = new SecureRandom();

    @Override
    public String generar() {
        byte[] bytes = new byte[BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
