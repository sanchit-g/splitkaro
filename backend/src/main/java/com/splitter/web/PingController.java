package com.splitter.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Unauthenticated liveness endpoint the frontend uses to confirm the API is reachable. */
@RestController
@RequestMapping("/api/public")
class PingController {

    record PingResponse(String status) {}

    @GetMapping("/ping")
    PingResponse ping() {
        return new PingResponse("ok");
    }
}
