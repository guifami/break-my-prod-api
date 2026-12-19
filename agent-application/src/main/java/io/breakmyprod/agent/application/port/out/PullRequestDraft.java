package io.breakmyprod.agent.application.port.out;

public record PullRequestDraft(String branch, String title, String body, String path, String content) {
}
