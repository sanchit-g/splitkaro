package com.splitter.web;

import com.splitter.application.CannotRemoveCreatorException;
import com.splitter.application.ExpenseNotFoundException;
import com.splitter.application.ExpenseVersionConflictException;
import com.splitter.application.GroupNotFoundException;
import com.splitter.application.InvalidSplitException;
import com.splitter.application.InviteExpiredException;
import com.splitter.application.InviteNotFoundException;
import com.splitter.application.NotAMemberException;
import com.splitter.application.NotGroupCreatorException;
import com.splitter.application.OutstandingBalanceException;
import com.splitter.application.ParticipantNotInGroupException;
import com.splitter.application.SettlementNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionTimedOutException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns exceptions into RFC 7807 ProblemDetail responses.
 * Framework exceptions (validation, 404, 405, ...) are handled by the base class;
 * domain exceptions get their own handlers as features are added.
 */
@RestControllerAdvice
@Slf4j
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /**
     * A group the caller may not see is reported exactly like one that does not exist.
     * Anything else would let somebody walk the id range and learn which groups are real.
     */
    @ExceptionHandler({GroupNotFoundException.class, NotAMemberException.class, ExpenseNotFoundException.class,
            SettlementNotFoundException.class})
    ProblemDetail handleNotFound(RuntimeException ex) {
        return problem(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    @ExceptionHandler(NotGroupCreatorException.class)
    ProblemDetail handleNotCreator(NotGroupCreatorException ex) {
        return problem(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage());
    }

    @ExceptionHandler(CannotRemoveCreatorException.class)
    ProblemDetail handleCannotRemoveCreator(CannotRemoveCreatorException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    @ExceptionHandler(InviteNotFoundException.class)
    ProblemDetail handleInviteNotFound(InviteNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    @ExceptionHandler(InviteExpiredException.class)
    ProblemDetail handleInviteExpired(InviteExpiredException ex) {
        return problem(HttpStatus.GONE, "Gone", ex.getMessage());
    }

    /**
     * The caller's own numbers do not split, or name someone outside the group. Both messages
     * describe only what the caller sent, and they need them to know what to fix.
     */
    @ExceptionHandler({InvalidSplitException.class, ParticipantNotInGroupException.class})
    ProblemDetail handleUnsplittable(RuntimeException ex) {
        return problem(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    /** The caller is a member, so the balance they are told about is one they can already see. */
    @ExceptionHandler(OutstandingBalanceException.class)
    ProblemDetail handleOutstandingBalance(OutstandingBalanceException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    @ExceptionHandler(ExpenseVersionConflictException.class)
    ProblemDetail handleVersionConflict(ExpenseVersionConflictException ex) {
        return problem(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    /**
     * A domain invariant said no. Requests are bean-validated first, so reaching here means
     * something the DTO could not express; the message stays generic rather than echoing
     * an exception that was not written for a stranger to read.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail handleInvalid(IllegalArgumentException ex) {
        log.warn("Rejected request", ex);
        return problem(HttpStatus.BAD_REQUEST, "Bad Request", "That request could not be accepted.");
    }

    /**
     * The request was fine but the database was too busy to serve it: the group lock was held
     * too long, a query ran out of time, or no connection was free. Not a 409, which would
     * tell the client to reload and decide again; here, sending the same thing again is right.
     */
    @ExceptionHandler({PessimisticLockingFailureException.class, QueryTimeoutException.class,
            TransactionTimedOutException.class, CannotCreateTransactionException.class})
    ResponseEntity<ProblemDetail> handleBusy(RuntimeException ex) {
        log.warn("Database busy, asking the client to retry", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "1")
                .body(problem(HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable",
                        "The server is busy. Please try again."));
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        // Never leak internal messages or stack traces to clients.
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        problem.setTitle("Internal Server Error");
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
