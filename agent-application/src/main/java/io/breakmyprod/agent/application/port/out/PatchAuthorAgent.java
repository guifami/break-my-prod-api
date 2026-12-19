package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.diagnosis.Diagnosis;
import io.breakmyprod.agent.domain.patch.PatchProposal;
import io.breakmyprod.agent.domain.patch.SourceFile;
import java.util.Optional;

@FunctionalInterface
public interface PatchAuthorAgent {

    /** Empty when no acceptable fix was produced. */
    AgentReply<Optional<PatchProposal>> write(Diagnosis diagnosis, SourceFile source);
}
