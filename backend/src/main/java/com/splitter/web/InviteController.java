package com.splitter.web;

import com.splitter.application.InviteLink;
import com.splitter.application.InvitePreview;
import com.splitter.application.InviteService;
import com.splitter.application.port.CurrentUser;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.invite.InviteToken;
import com.splitter.web.GroupResponses.GroupResponse;
import com.splitter.web.GroupResponses.InviteLinkResponse;
import com.splitter.web.GroupResponses.InvitePreviewResponse;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Invite links: issuing them, retiring them, looking at one, and redeeming it. */
@RestController
class InviteController {

    private final InviteService invites;
    private final CurrentUser currentUser;
    private final GroupAssembler assembler;

    InviteController(InviteService invites, CurrentUser currentUser, GroupAssembler assembler) {
        this.invites = invites;
        this.currentUser = currentUser;
        this.assembler = assembler;
    }

    @Operation(summary = "Issue an invite link",
            description = "Any member may invite. Issuing replaces the group's previous link, "
                    + "which stops working. The token cannot be read back afterwards: only its "
                    + "hash is stored.")
    @PostMapping("/api/groups/{id}/invite")
    InviteLinkResponse issue(@PathVariable long id) {
        InviteLink link = invites.issue(GroupId.of(id), caller());
        return new InviteLinkResponse(link.token().value());
    }

    @Operation(summary = "Retire the current invite link")
    @DeleteMapping("/api/groups/{id}/invite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@PathVariable long id) {
        invites.revoke(GroupId.of(id), caller());
    }

    @Operation(summary = "What a link leads to",
            description = "Open to anyone holding the link, so the page can be shown before "
                    + "signing in. Tells them the group's name and size, and nothing else.")
    @GetMapping("/api/public/invites/{token}")
    InvitePreviewResponse preview(@PathVariable String token) {
        InvitePreview preview = invites.preview(InviteToken.of(token));
        return new InvitePreviewResponse(preview.groupName().value(), preview.memberCount());
    }

    @Operation(summary = "Join the group behind a link",
            description = "Joining twice is not an error; the group is returned either way.")
    @PostMapping("/api/invites/{token}/accept")
    GroupResponse accept(@PathVariable String token) {
        return assembler.toResponse(invites.accept(InviteToken.of(token), caller()));
    }

    private UserId caller() {
        return currentUser.require().id();
    }
}
