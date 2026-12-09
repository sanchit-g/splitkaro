package com.splitter.infrastructure.security;

import com.splitter.application.port.CurrentUser;
import com.splitter.application.port.UserRepository;
import com.splitter.domain.user.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Answers {@link CurrentUser} from the Spring Security session: the session holds the user
 * id, and the user is read back each request so their details are never stale.
 */
@Component
class SecurityContextCurrentUser implements CurrentUser {

    private final UserRepository users;

    SecurityContextCurrentUser(UserRepository users) {
        this.users = users;
    }

    @Override
    public Optional<User> find() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        return Optional.of(authentication.getPrincipal())
                .filter(AppPrincipal.class::isInstance)
                .map(AppPrincipal.class::cast)
                .map(AppPrincipal::userId)
                .flatMap(users::findById);
    }
}
