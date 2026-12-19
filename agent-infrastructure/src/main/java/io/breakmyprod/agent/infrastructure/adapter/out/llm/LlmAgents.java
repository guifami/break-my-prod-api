package io.breakmyprod.agent.infrastructure.adapter.out.llm;

import io.breakmyprod.agent.application.port.out.AgentReply;
import io.breakmyprod.agent.application.port.out.InvestigationBrief;
import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.diagnosis.Review;
import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.incident.RootCause;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.patch.SourceFile;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;

/** The agents backed by language models. Prompts live in {@code resources/prompts}. */
public class LlmAgents {

    private final AgentChat triageChat;
    private final AgentChat reasoningChat;
    private final AgentPrompts prompts;
    private final Supplier<ToolRecorder> tools;

    record DiagnosisAnswer(RootCause rootCause, String component, String summary, double confidence,
                           List<String> citations) {

        Diagnosis toDiagnosis() {
            List<String> references = citations.stream().map(item -> item.replaceAll("[\\[\\]]", "").strip()).toList();
            return new Diagnosis(rootCause, component, summary, confidence, references);
        }
    }

    record ReviewAnswer(boolean approved, String critique) {

        Review toReview() {
            return new Review(approved, critique);
        }
    }

    record PatchAnswer(String javaSource, String explanation) {
    }

    /**
     * @param triageChat    small model, which can be the fine-tuned one
     * @param reasoningChat large model
     * @param tools         creates a fresh set of read-only tools for each investigation
     */
    public LlmAgents(AgentChat triageChat, AgentChat reasoningChat, AgentPrompts prompts,
                     Supplier<ToolRecorder> tools) {
        this.triageChat = triageChat;
        this.reasoningChat = reasoningChat;
        this.prompts = prompts;
        this.tools = tools;
    }

    public AgentReply<RootCause> triage(EvidenceDossier dossier) {
        return triageChat.askText(prompts.triage(), dossier.text(), LlmAgents::parseLabel);
    }

    public AgentReply<Diagnosis> investigate(InvestigationBrief brief) {
        String input = """
                HIPÓTESE DA TRIAGEM (pode estar errada): %s

                OBJEÇÕES DO REVISOR ATÉ AGORA:
                %s

                <evidencias>
                %s
                </evidencias>""".formatted(brief.hypothesis(), String.join("\n", brief.objections()),
                brief.dossier().text());
        return reasoningChat.ask(prompts.investigator(), input, DiagnosisAnswer.class, DiagnosisAnswer::toDiagnosis,
                tools.get());
    }

    public AgentReply<Review> review(Diagnosis diagnosis, EvidenceDossier dossier) {
        String input = """
                DIAGNÓSTICO PROPOSTO
                causa: %s
                componente: %s
                resumo: %s
                citações: %s

                <evidencias>
                %s
                </evidencias>""".formatted(diagnosis.rootCause(), diagnosis.component(), diagnosis.summary(),
                diagnosis.citations(), dossier.text());
        return reasoningChat.ask(prompts.reviewer(), input, ReviewAnswer.class, ReviewAnswer::toReview);
    }

    public AgentReply<Optional<PatchProposal>> write(Diagnosis diagnosis, SourceFile source) {
        String input = """
                CAUSA RAIZ: %s
                RESUMO: %s

                <arquivo nome="%s">
                %s
                </arquivo>""".formatted(diagnosis.rootCause(), diagnosis.summary(), source.component(),
                source.content());
        return reasoningChat.ask(prompts.fixer(), input, PatchAnswer.class,
                answer -> PatchProposal.from(source, answer.javaSource(), answer.explanation()));
    }

    /** Small models add words around the label, so the first known label in the text wins. */
    private static RootCause parseLabel(String text) {
        String answer = text.toUpperCase(Locale.ROOT);
        return Arrays.stream(RootCause.values())
                .filter(cause -> answer.contains(cause.name()))
                .findFirst()
                .orElse(RootCause.UNKNOWN);
    }
}
