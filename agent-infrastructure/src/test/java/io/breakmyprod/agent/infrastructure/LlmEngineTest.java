package io.breakmyprod.agent.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.breakmyprod.agent.application.port.in.DecideRemediationUseCase;
import io.breakmyprod.agent.application.port.in.OpenIncidentUseCase;
import io.breakmyprod.agent.application.port.in.QueryIncidentsUseCase;
import io.breakmyprod.agent.application.port.in.SearchKnowledgeUseCase;
import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.application.port.out.InvestigationBrief;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.evidence.Evidence;
import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.evidence.EvidenceSource;
import io.breakmyprod.agent.domain.incident.Incident;
import io.breakmyprod.agent.domain.incident.IncidentStatus;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.incident.Scenario;
import io.breakmyprod.agent.infrastructure.adapter.out.knowledge.HostedEmbeddingModel;
import io.breakmyprod.agent.infrastructure.adapter.out.llm.LlmAgents;
import io.breakmyprod.agent.infrastructure.support.FakeGitHub;
import io.breakmyprod.agent.infrastructure.support.FakeLab;
import io.breakmyprod.agent.infrastructure.support.FakeLlm;
import io.breakmyprod.agent.infrastructure.support.StubHttpServer.Request;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The same application powered by a language model, down to the HTTP calls it makes. */
@SpringBootTest(properties = {
    "DATABASE_URL=jdbc:h2:mem:llm;DB_CLOSE_DELAY=-1",
    "EMBEDDINGS=hosted",
    "AGENT_ENGINE=llm",
    "LLM_API_KEY=test-key",
    "OWNER_TOKEN=owner-secret",
    "GITHUB_TOKEN=github-token",
    "GITHUB_REPOSITORY=owner/repo"
})
@AutoConfigureMockMvc
class LlmEngineTest {

    private static final FakeLab LAB = new FakeLab();
    private static final FakeLlm LLM = new FakeLlm();
    private static final FakeGitHub GITHUB = new FakeGitHub();
    private static final EvidenceDossier DOSSIER =
            new EvidenceDossier(List.of(new Evidence("logs", EvidenceSource.LOGS, "{braces} are not templates")));

    @Autowired
    private OpenIncidentUseCase opening;

    @Autowired
    private DecideRemediationUseCase remediation;

    @Autowired
    private QueryIncidentsUseCase incidents;

    @Autowired
    private LlmAgents agents;

    @Autowired
    private SearchKnowledgeUseCase knowledge;

    @Autowired
    private EmbeddingModel embeddings;

    @Autowired
    private MockMvc http;

    @Autowired
    private JsonMapper json;

    @DynamicPropertySource
    static void addresses(DynamicPropertyRegistry registry) {
        registry.add("LAB_URL", LAB::url);
        registry.add("LLM_BASE_URL", LLM::url);
        registry.add("agent.github.api-url", GITHUB::url);
    }

    @AfterEach
    void defaultAnswers() {
        LLM.answerTriageWith("DEADLOCK");
        LLM.askForTools(1);
        LLM.goDown(false);
    }

    @AfterAll
    static void stop() {
        LAB.close();
        LLM.close();
        GITHUB.close();
    }

    @Test
    void investigatesWithToolsWritesAPatchAndOpensAPullRequest() throws Exception {
        Incident opened = opening.open(Scenario.DEADLOCK);
        Incident diagnosed = await().until(() -> incidents.byId(opened.id()),
                incident -> incident.status() == IncidentStatus.AWAITING_APPROVAL);

        assertThat(diagnosed.diagnosis().citations()).containsExactly("logs", "tool:get_thread_dump");
        assertThat(diagnosed.patch().patchedContent()).isEqualTo(FakeLlm.PATCHED);
        assertThat(diagnosed.patch().original().path()).isEqualTo("lab/StockTransfer.java");
        assertThat(diagnosed.usage().total()).isPositive();
        assertThat(incidents.timeline(opened.id(), 0)).extracting(event -> event.entry().message())
                .anySatisfy(message -> assertThat(message).contains("tool:get_thread_dump"))
                .anySatisfy(message -> assertThat(message).contains("fake-model"));

        http.perform(get("/api/incidents/" + opened.id()))
                .andExpect(jsonPath("$.patch.original").value(FakeLab.SOURCE))
                .andExpect(jsonPath("$.patch.patched").value(FakeLlm.PATCHED));

        String publish = "/api/incidents/" + opened.id() + "/pull-request";
        http.perform(post(publish)).andExpect(status().isForbidden());
        http.perform(post(publish).header("X-Owner-Token", "guess")).andExpect(status().isForbidden());
        http.perform(post(publish).header("X-Owner-Token", "owner-secret"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value(FakeGitHub.PULL_REQUEST));
        assertThePatchWasCommittedToItsOwnBranch(opened);

        assertThat(remediation.approve(opened.id()).status()).isEqualTo(IncidentStatus.RESOLVED);
    }

    @Test
    void theRulesTakeOverWhenTheModelIsDown() {
        LLM.goDown(true);

        Incident opened = opening.open(Scenario.DEADLOCK);
        Incident diagnosed = await().until(() -> incidents.byId(opened.id()),
                incident -> incident.status() == IncidentStatus.AWAITING_APPROVAL);

        assertThat(diagnosed.diagnosisCorrect()).isTrue();
        assertThat(diagnosed.findPatch()).isEmpty();
        assertThat(diagnosed.usage().total()).isZero();
        assertThat(incidents.timeline(opened.id(), 0)).extracting(event -> event.entry().message())
                .anySatisfy(message -> assertThat(message).contains("(regras)"));
        assertThat(remediation.reject(opened.id()).status()).isEqualTo(IncidentStatus.REJECTED);
    }

    @Test
    void searchesWithEmbeddingsFromTheApi() {
        assertThat(embeddings).isInstanceOf(HostedEmbeddingModel.class);
        assertThat(knowledge.search("deadlock entre threads", 1)).extracting(hit -> hit.document().id())
                .containsExactly("runbook:deadlock-entre-threads");
        assertThat(LLM.requests()).filteredOn(request -> request.path().equals("/v1/embeddings"))
                .last().satisfies(request -> {
                    assertThat(request.header("Authorization")).isEqualTo("Bearer test-key");
                    assertThat(request.body()).contains("deadlock entre threads", "bge-m3");
                });
    }

    @Test
    void neverSendsSecretsFromToolsToTheModel() {
        agents.investigate(new InvestigationBrief(DOSSIER, RootCause.UNKNOWN, List.of("prove it")));

        assertThat(LLM.requests()).extracting(Request::body)
                .anySatisfy(body -> assertThat(body).contains("token=[REDACTED]", "Cite this as"))
                .noneSatisfy(body -> assertThat(body).contains("token=abc"));
    }

    @Test
    void stopsAnAgentThatKeepsAskingForTools() {
        LLM.askForTools(6);

        AgentReply<Diagnosis> reply = agents.investigate(new InvestigationBrief(DOSSIER, RootCause.UNKNOWN, List.of()));

        assertThat(reply.gathered()).hasSize(4);
        assertThat(LLM.requests()).extracting(Request::body)
                .anySatisfy(body -> assertThat(body).contains("Tool limit reached"));
    }

    @Test
    void anUnexpectedLabelIsAnUnknownCause() {
        LLM.answerTriageWith("I am not sure");

        AgentReply<RootCause> reply = agents.triage(DOSSIER);

        assertThat(reply.value()).isEqualTo(RootCause.UNKNOWN);
        assertThat(reply.engine()).isEqualTo("fake-model");
    }

    @Test
    void everyCallSaysHowLongTheAnswerMayBe() {
        agents.triage(DOSSIER);
        agents.investigate(new InvestigationBrief(DOSSIER, RootCause.UNKNOWN, List.of()));

        assertThat(LLM.requests()).filteredOn(request -> request.path().equals("/v1/chat/completions"))
                .extracting(Request::body)
                .anySatisfy(body -> assertThat(body).contains("\"max_tokens\":1024"))
                .anySatisfy(body -> assertThat(body).contains("\"max_tokens\":4096"))
                .allSatisfy(body -> assertThat(body).contains("\"max_tokens\":"));
    }

    private void assertThePatchWasCommittedToItsOwnBranch(Incident incident) {
        Request commit = GITHUB.requests().stream().filter(call -> call.method().equals("PUT")).findFirst()
                .orElseThrow();
        JsonNode body = json.readTree(commit.body());
        assertThat(commit.path()).isEqualTo("/repos/owner/repo/contents/lab/StockTransfer.java");
        assertThat(commit.header("Authorization")).isEqualTo("Bearer github-token");
        assertThat(body.get("branch").asString()).isEqualTo("fix/incident-" + incident.id());
        assertThat(body.get("sha").asString()).isEqualTo("file-sha");
        assertThat(new String(Base64.getDecoder().decode(body.get("content").asString()), StandardCharsets.UTF_8))
                .isEqualTo(FakeLlm.PATCHED);
        assertThat(GITHUB.requests()).extracting(Request::path).noneMatch(path -> path.contains("merge"));
    }
}
