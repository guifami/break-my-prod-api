package io.breakmyprod.agent.infrastructure.adapter.in.rest;

import io.breakmyprod.agent.application.incident.ConcurrentUpdateException;
import io.breakmyprod.agent.application.incident.IncidentNotFoundException;
import io.breakmyprod.agent.application.incident.LabBusyException;
import io.breakmyprod.agent.application.incident.PatchUnavailableException;
import io.breakmyprod.agent.application.incident.PullRequestsDisabledException;
import io.breakmyprod.agent.domain.incident.IllegalTransitionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Translates business errors to RFC 9457 problem details. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler
    public ProblemDetail notFound(IncidentNotFoundException failure) {
        return problem(HttpStatus.NOT_FOUND, failure);
    }

    @ExceptionHandler
    public ProblemDetail busy(LabBusyException failure) {
        ProblemDetail problem = problem(HttpStatus.CONFLICT, failure);
        problem.setProperty("activeIncident", failure.activeIncident().value());
        return problem;
    }

    @ExceptionHandler({IllegalTransitionException.class, ConcurrentUpdateException.class,
            PatchUnavailableException.class})
    public ProblemDetail conflict(RuntimeException failure) {
        return problem(HttpStatus.CONFLICT, failure);
    }

    @ExceptionHandler
    public ProblemDetail forbidden(OwnerOnlyException failure) {
        return problem(HttpStatus.FORBIDDEN, failure);
    }

    @ExceptionHandler
    public ProblemDetail unavailable(PullRequestsDisabledException failure) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE, failure);
    }

    private static ProblemDetail problem(HttpStatus status, RuntimeException failure) {
        return ProblemDetail.forStatusAndDetail(status, failure.getMessage());
    }
}
