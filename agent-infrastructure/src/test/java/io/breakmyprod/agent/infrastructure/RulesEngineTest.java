package io.breakmyprod.agent.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.mockStatic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.infrastructure.adapter.in.mcp.IncidentMcpTools;
import io.breakmyprod.agent.infrastructure.support.FakeLab;
import io.breakmyprod.agent.infrastructure.support.TestEmbeddings;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The whole application, without an API key, against a lab that speaks real HTTP and MCP. */
@SpringBootTest(properties = {
    "DATABASE_URL=jdbc:h2:mem:rules;DB_CLOSE_DELAY=-1",
    "spring.ai.model.embedding=none",
    "ALLOWED_ORIGINS=https://front.example"
})
@AutoConfigureMockMvc
@Import(TestEmbeddings.class)
class RulesEngineTest {

    private static final FakeLab LAB = new FakeLab();

    @Autowired
    private MockMvc http;

    @Autowired
    private JsonMapper json;

    @Autowired
    private IncidentMcpTools mcp;

    @Autowired
    private Telemetry telemetry;

    @DynamicPropertySource
    static void addresses(DynamicPropertyRegistry registry) {
        registry.add("LAB_URL", LAB::url);
    }

    @AfterAll
    static void stop() {
        LAB.close();
    }

    @Test
    void aVisitorBreaksWatchesAndApproves() throws Exception {
        http.perform(get("/api/incidents/active")).andExpect(status().isNoContent());

        String id = open();
        JsonNode waiting = waitForDecision(id);
        assertThat(waiting.get("diagnosis").get("rootCause").asString()).isEqualTo("DEADLOCK");
        assertThat(waiting.get("diagnosis").get("correct").asBoolean()).isTrue();

        http.perform(get("/api/incidents/active")).andExpect(jsonPath("$.id").value(id));
        http.perform(post("/api/incidents").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scenario\":\"MEMORY_LEAK\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.activeIncident").value(id));

        http.perform(post("/api/incidents/" + id + "/approval"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
        assertThat(LAB.controlCalls())
                .containsSequence("/internal/mitigations/INTERRUPT_STUCK_WORKERS", "/internal/reset");

        assertTheStoryIsAvailable(id);
        assertEveryoneCanQueryThroughMcp(id);
    }

    @Test
    void everyoneSeesTheShopAsItIs() {
        await().untilAsserted(() -> http.perform(get("/api/shop"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthy").isBoolean())
                .andExpect(jsonPath("$.metrics['jvm.threads.deadlocked']").isNumber()));
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        for (String body : new String[] {"{}", "{\"scenario\":\"EARTHQUAKE\"}"}) {
            http.perform(post("/api/incidents").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        http.perform(get("/api/knowledge").param("query", " ")).andExpect(status().isBadRequest());
        http.perform(get("/api/incidents/not-a-uuid")).andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheConfiguredFrontEndPassesCors() throws Exception {
        http.perform(options("/api/incidents").header("Origin", "https://front.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(header().string("Access-Control-Allow-Origin", "https://front.example"));
        http.perform(options("/api/incidents").header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reportsErrorsOfTheMcpServer() {
        assertThat(telemetry.source("StockTransfer").content()).isEqualTo(FakeLab.SOURCE);
        assertThatThrownBy(() -> telemetry.source("Nope")).hasMessageContaining("Unknown component 'Nope'");
    }

    @Test
    void startsTheApplication() {
        String[] arguments = {"--x"};
        try (MockedStatic<SpringApplication> spring = mockStatic(SpringApplication.class)) {
            AgentApplication.main(arguments);

            spring.verify(() -> SpringApplication.run(AgentApplication.class, arguments));
        }
    }

    private void assertTheStoryIsAvailable(String id) throws Exception {
        http.perform(get("/api/incidents")).andExpect(jsonPath("$[0].id").value(id));
        String timeline = http.perform(get("/api/incidents/" + id + "/timeline"))
                .andExpect(jsonPath("$[0].actor").value("VISITOR"))
                .andReturn().getResponse().getContentAsString();
        int last = json.readTree(timeline).get(json.readTree(timeline).size() - 1).get("sequence").asInt();
        String stream = http.perform(get("/api/incidents/" + id + "/stream").header("Last-Event-ID", last - 1))
                .andExpect(request().asyncStarted())
                .andReturn().getResponse().getContentAsString();
        assertThat(stream).contains("id:" + last, "event:timeline").doesNotContain("id:" + (last - 1));
        http.perform(get("/api/scoreboard")).andExpect(jsonPath("$.accuracy").value(1.0));
        http.perform(get("/api/knowledge").param("query", "deadlock entre threads"))
                .andExpect(jsonPath("$[0].title").value(org.hamcrest.Matchers.containsString("Deadlock")));
    }

    private void assertEveryoneCanQueryThroughMcp(String id) {
        assertThat(mcp.latest().incidents()).singleElement()
                .satisfies(incident -> assertThat(incident.id()).hasToString(id));
        assertThat(mcp.incident(id).timeline()).isNotEmpty();
        assertThat(mcp.search("disco cheio").results()).isNotEmpty();
        assertThat(mcp.scoreboard().correct()).isEqualTo(1);
    }

    private String open() throws Exception {
        String body = http.perform(post("/api/incidents").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scenario\":\"DEADLOCK\"}"))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asString();
    }

    private JsonNode waitForDecision(String id) {
        return await().until(() -> json.readTree(http.perform(get("/api/incidents/" + id))
                        .andReturn().getResponse().getContentAsString()),
                incident -> incident.get("status").asString().equals("AWAITING_APPROVAL"));
    }
}
