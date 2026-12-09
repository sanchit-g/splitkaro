package com.splitter.web;

import com.splitter.application.port.CurrentUser;
import com.splitter.domain.user.User;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Who is signed in. The frontend calls this on load to decide between app and login page. */
@RestController
@RequestMapping("/api")
class MeController {

    private final CurrentUser currentUser;

    MeController(CurrentUser currentUser) {
        this.currentUser = currentUser;
    }

    record CurrentUserResponse(long id, String name, String email, String avatarUrl) {

        static CurrentUserResponse of(User user) {
            return new CurrentUserResponse(
                    user.id().value(),
                    user.profile().name(),
                    user.profile().email(),
                    user.profile().avatarUrl());
        }
    }

    @Operation(summary = "The signed-in user", description = "Answers 401 when nobody is signed in.")
    @GetMapping("/me")
    CurrentUserResponse me() {
        return CurrentUserResponse.of(currentUser.require());
    }
}
