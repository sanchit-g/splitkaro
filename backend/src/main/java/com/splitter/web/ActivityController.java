package com.splitter.web;

import com.splitter.application.ActivityService;
import com.splitter.application.port.CurrentUser;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.web.ActivityResponses.ActivityPageResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/** The two feeds. Read-only: entries are written by the operations they describe. */
@RestController
class ActivityController {

    private final ActivityService activity;
    private final ActivityAssembler assembler;
    private final CurrentUser currentUser;

    ActivityController(ActivityService activity, ActivityAssembler assembler, CurrentUser currentUser) {
        this.activity = activity;
        this.assembler = assembler;
        this.currentUser = currentUser;
    }

    @Operation(summary = "One group's history, newest first", description = "Members only; 404 otherwise.")
    @GetMapping("/api/groups/{groupId}/activity")
    ActivityPageResponse forGroup(@PathVariable long groupId,
                                  @RequestParam(required = false) String after,
                                  @RequestParam(defaultValue = "" + ExpenseController.DEFAULT_PAGE_SIZE)
                                  @Min(1) @Max(ExpenseController.MAX_PAGE_SIZE) int limit) {
        return assembler.toResponse(activity.forGroup(GroupId.of(groupId), caller(),
                Optional.ofNullable(after).map(CursorCodec::decode), limit));
    }

    @Operation(summary = "Everything across the groups I am in, newest first")
    @GetMapping("/api/activity")
    ActivityPageResponse forMe(@RequestParam(required = false) String after,
                               @RequestParam(defaultValue = "" + ExpenseController.DEFAULT_PAGE_SIZE)
                               @Min(1) @Max(ExpenseController.MAX_PAGE_SIZE) int limit) {
        return assembler.toResponse(activity.forUser(caller(),
                Optional.ofNullable(after).map(CursorCodec::decode), limit));
    }

    private UserId caller() {
        return currentUser.require().id();
    }
}
