package io.breakmyprod.agent.application.port.out;

import java.net.URI;

public interface PullRequestGateway {

    URI open(PullRequestDraft draft);
}
