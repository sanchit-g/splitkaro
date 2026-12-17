package com.splitter.web;

import com.splitter.application.GroupService;
import com.splitter.application.MembershipService;
import com.splitter.application.port.CurrentUser;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.web.GroupResponses.GroupResponse;
import com.splitter.web.GroupResponses.GroupSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Groups: making them, reading them, renaming them, and who is in them. */
@RestController
@RequestMapping("/api/groups")
class GroupController {

    private final GroupService groups;
    private final MembershipService memberships;
    private final CurrentUser currentUser;
    private final GroupAssembler assembler;

    GroupController(GroupService groups, MembershipService memberships,
                    CurrentUser currentUser, GroupAssembler assembler) {
        this.groups = groups;
        this.memberships = memberships;
        this.currentUser = currentUser;
        this.assembler = assembler;
    }

    record CreateGroupRequest(
            @NotBlank @Size(max = GroupName.MAX_LENGTH) String name) {
    }

    record RenameGroupRequest(
            @NotBlank @Size(max = GroupName.MAX_LENGTH) String name) {
    }

    @Operation(summary = "Create a group", description = "The caller becomes its creator and first member.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    GroupResponse create(@Valid @RequestBody CreateGroupRequest request) {
        Group group = groups.create(caller(), GroupName.of(request.name()));
        return assembler.toResponse(group);
    }

    @Operation(summary = "The caller's groups")
    @GetMapping
    List<GroupSummaryResponse> list() {
        return groups.listFor(caller()).stream().map(GroupSummaryResponse::of).toList();
    }

    @Operation(summary = "One group, with its members",
            description = "Answers 404 when the group does not exist or the caller is not in it.")
    @GetMapping("/{id}")
    GroupResponse get(@PathVariable long id) {
        return assembler.toResponse(groups.get(GroupId.of(id), caller()));
    }

    @Operation(summary = "Rename a group", description = "Only the creator may rename it.")
    @PatchMapping("/{id}")
    GroupResponse rename(@PathVariable long id, @Valid @RequestBody RenameGroupRequest request) {
        return assembler.toResponse(
                groups.rename(GroupId.of(id), caller(), GroupName.of(request.name())));
    }

    @Operation(summary = "Leave a group", description = "The creator cannot leave their own group.")
    @DeleteMapping("/{id}/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leave(@PathVariable long id) {
        memberships.leave(GroupId.of(id), caller());
    }

    @Operation(summary = "Remove a member", description = "Only the creator may remove somebody.")
    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable long id, @PathVariable long userId) {
        memberships.remove(GroupId.of(id), caller(), UserId.of(userId));
    }

    private UserId caller() {
        return currentUser.require().id();
    }
}
