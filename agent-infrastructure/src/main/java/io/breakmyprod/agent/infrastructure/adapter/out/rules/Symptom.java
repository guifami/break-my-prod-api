package io.breakmyprod.agent.infrastructure.adapter.out.rules;

import io.breakmyprod.agent.domain.evidence.EvidenceDossier;
import io.breakmyprod.agent.domain.incident.RootCause;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

/** Known failure signatures: which evidence shows them and what they mean. */
enum Symptom {

    DEADLOCKED_THREADS(RootCause.DEADLOCK, "StockTransfer", "metrics", "jvm\\.threads\\.deadlocked=[1-9]",
            "A JVM encontrou threads presas esperando uma pela outra nas transferências de estoque."),
    EXHAUSTED_POOL(RootCause.CONNECTION_LEAK, "OrderStore", "logs", "Connection is not available",
            "O pool ficou sem conexões livres: pedidos que falham não devolvem a conexão."),
    QUEUED_PAYMENTS(RootCause.MISSING_TIMEOUT, "PaymentDispatcher", "metrics", "payments\\.queue\\.size=[1-9]",
            "Todos os workers de pagamento esperam o gateway sem limite de tempo e a fila cresce."),
    GROWING_CACHE(RootCause.MEMORY_LEAK, "CartCache", "metrics", "cart\\.cache\\.entries=\\d{4,}",
            "O cache de carrinhos só cresce: nenhuma sessão é removida.");

    private final RootCause cause;
    private final String component;
    private final String reference;
    private final Pattern signature;
    private final String explanation;

    Symptom(RootCause cause, String component, String reference, String signature, String explanation) {
        this.cause = cause;
        this.component = component;
        this.reference = reference;
        this.signature = Pattern.compile(signature);
        this.explanation = explanation;
    }

    static Optional<Symptom> in(EvidenceDossier dossier) {
        return Arrays.stream(values()).filter(symptom -> symptom.visibleIn(dossier)).findFirst();
    }

    RootCause cause() {
        return cause;
    }

    String component() {
        return component;
    }

    String reference() {
        return reference;
    }

    String explanation() {
        return explanation;
    }

    private boolean visibleIn(EvidenceDossier dossier) {
        return dossier.items().stream()
                .filter(item -> item.reference().equals(reference))
                .anyMatch(item -> signature.matcher(item.content()).find());
    }
}
