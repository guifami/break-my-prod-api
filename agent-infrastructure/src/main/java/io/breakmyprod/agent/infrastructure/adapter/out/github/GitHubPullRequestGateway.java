package io.breakmyprod.agent.infrastructure.adapter.out.github;

import io.breakmyprod.agent.application.port.out.PullRequestDraft;
import io.breakmyprod.agent.application.port.out.PullRequestGateway;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

/** Creates a branch, commits the single patched file and opens a pull request. It never merges. */
public class GitHubPullRequestGateway implements PullRequestGateway {

    private final RestClient github;
    private final String baseBranch;

    private record GitRef(GitObject object) {
    }

    private record GitObject(String sha) {
    }

    private record PullRequest(URI html_url) {
    }

    public GitHubPullRequestGateway(RestClient.Builder builder, String apiUrl, String repository, String token,
                                    String baseBranch) {
        this.github = builder.baseUrl(apiUrl + "/repos/" + repository)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .build();
        this.baseBranch = baseBranch;
    }

    @Override
    public URI open(PullRequestDraft draft) {
        String baseCommit = github.get().uri("/git/ref/heads/" + baseBranch).retrieve().body(GitRef.class)
                .object().sha();
        post("/git/refs", Map.of("ref", "refs/heads/" + draft.branch(), "sha", baseCommit), GitRef.class);
        commit(draft);
        return post("/pulls", Map.of("title", draft.title(), "body", draft.body(), "head", draft.branch(),
                "base", baseBranch), PullRequest.class).html_url();
    }

    private void commit(PullRequestDraft draft) {
        String fileUri = "/contents/" + draft.path();
        GitObject current = github.get().uri(fileUri + "?ref=" + baseBranch).retrieve().body(GitObject.class);
        String content = Base64.getEncoder().encodeToString(draft.content().getBytes(StandardCharsets.UTF_8));
        github.put().uri(fileUri)
                .body(Map.of("message", draft.title(), "content", content, "sha", current.sha(),
                        "branch", draft.branch()))
                .retrieve()
                .toBodilessEntity();
    }

    private <T> T post(String path, Map<String, String> body, Class<T> type) {
        return github.post().uri(path).body(body).retrieve().body(type);
    }
}
