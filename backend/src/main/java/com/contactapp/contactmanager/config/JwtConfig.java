package com.contactapp.contactmanager.config;

import java.util.Optional;
import com.contactapp.contactmanager.entity.User;
import com.contactapp.contactmanager.repository.UserRepository;
import com.contactapp.contactmanager.service.JwtService;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Sets up the two JWT tools, both using the SAME secret key:
 *  - JwtEncoder: creates + signs a token when a user logs in
 *  - JwtDecoder: checks the signature + expiry of the token on every later request
 * If anyone changes even one letter of a token, the signature no longer matches and it is rejected.
 */
@Configuration
public class JwtConfig {

    @Bean
    public SecretKey jwtSecretKey(@Value("${app.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            // fail at startup instead of running with a weak secret
            throw new IllegalStateException("JWT_SECRET must be at least 32 characters long");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey, UserRepository userRepository) {
        NimbusJwtDecoder decoder =
                NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
        // the usual checks (expiry...) AND our own: was the token made after the last password change?
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(), currentTokenVersion(userRepository)));
        return decoder;
    }

    // If the database is down we must not call the token "invalid" (that would log everybody out)
    private static Optional<User> findUser(UserRepository userRepository, Jwt jwt) {
        Long userId = Long.valueOf(jwt.getSubject());
        try {
            return userRepository.findById(userId);
        } catch (RuntimeException e) {
            throw new TokenCheckUnavailableException(e);
        }
    }

    // Costs one small database lookup per request, which is what lets us cancel tokens early
    private static OAuth2TokenValidator<Jwt> currentTokenVersion(UserRepository userRepository) {
        OAuth2Error outdated = new OAuth2Error("invalid_token", "This login is no longer valid", null);
        return jwt -> {
            Number version = jwt.getClaim(JwtService.VERSION_CLAIM);
            boolean current = version != null && findUser(userRepository, jwt)
                    .filter(user -> user.getTokenVersion() == version.intValue())
                    .isPresent();
            return current ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(outdated);
        };
    }
}
