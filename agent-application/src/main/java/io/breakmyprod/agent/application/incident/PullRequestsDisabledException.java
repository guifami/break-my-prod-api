package io.breakmyprod.agent.application.incident;

public class PullRequestsDisabledException extends RuntimeException {

    public PullRequestsDisabledException() {
        super("Pull requests are disabled: set GITHUB_TOKEN and GITHUB_REPOSITORY");
    }
}
