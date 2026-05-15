package com.shopmcp.user.service;

import com.shopmcp.user.config.PasswordProperties;
import com.shopmcp.user.exception.WeakPasswordException;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class PasswordPolicy {

    private static final Pattern LETTER = Pattern.compile("\\p{L}");
    private static final Pattern DIGIT = Pattern.compile("\\d");

    private final PasswordProperties properties;

    public PasswordPolicy(PasswordProperties properties) {
        this.properties = properties;
    }

    public Mono<Void> check(String password, String email) {
        return Mono.defer(() -> {
            if (password.length() < properties.minLength() || password.length() > properties.maxLength()) {
                return weak("Password must be between " + properties.minLength() + " and "
                        + properties.maxLength() + " characters.");
            }
            if (!LETTER.matcher(password).find() || !DIGIT.matcher(password).find()) {
                return weak("Password must contain at least one letter and one digit.");
            }
            if (password.equalsIgnoreCase(email)) {
                return weak("Password must not be the same as the email.");
            }
            return Mono.empty();
        });
    }

    public Mono<Void> checkChange(String newPassword, String currentPassword, String email) {
        return check(newPassword, email).then(Mono.defer(() -> newPassword.equals(currentPassword)
                ? weak("New password must differ from the current password.")
                : Mono.<Void>empty()));
    }

    private static Mono<Void> weak(String detail) {
        return Mono.error(new WeakPasswordException(detail));
    }
}
