package io.breakmyprod.agent.application.port.out;

import io.breakmyprod.agent.domain.incident.MitigationAction;
import io.breakmyprod.agent.domain.incident.Scenario;

/** Write access to the shop. Never handed to a language model. */
public interface ChaosControl {

    void inject(Scenario scenario);

    void mitigate(MitigationAction action);

    void reset();
}
