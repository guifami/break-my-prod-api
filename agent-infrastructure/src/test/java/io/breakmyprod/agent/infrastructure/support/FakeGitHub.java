package io.breakmyprod.agent.infrastructure.support;

import io.breakmyprod.agent.infrastructure.support.StubHttpServer.Request;
import io.breakmyprod.agent.infrastructure.support.StubHttpServer.Response;
import java.util.List;

public class FakeGitHub implements AutoCloseable {

    public static final String PULL_REQUEST = "https://github.com/owner/repo/pull/1";

    private final StubHttpServer server = new StubHttpServer(FakeGitHub::respond);

    public String url() {
        return server.url();
    }

    public List<Request> requests() {
        return server.requests();
    }

    private static Response respond(Request request) {
        if (request.path().endsWith("/pulls")) {
            return new Response(201, "{\"html_url\":\"" + PULL_REQUEST + "\",\"number\":1}");
        }
        if (request.path().contains("/git/")) {
            return Response.json("{\"ref\":\"refs/heads/main\",\"object\":{\"sha\":\"base-commit\"}}");
        }
        return Response.json("{\"sha\":\"file-sha\",\"name\":\"StockTransfer.java\"}");
    }

    @Override
    public void close() {
        server.close();
    }
}
