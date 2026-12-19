package io.breakmyprod.agent.infrastructure.adapter.out.messaging;

import io.breakmyprod.agent.application.port.in.InvestigateIncidentUseCase;
import io.breakmyprod.agent.application.port.out.InvestigationDispatcher;
import io.breakmyprod.agent.domain.incident.IncidentId;
import java.util.concurrent.Executor;

public class AsyncInvestigationDispatcher implements InvestigationDispatcher {

    private final Executor executor;
    private final InvestigateIncidentUseCase investigation;

    public AsyncInvestigationDispatcher(Executor executor, InvestigateIncidentUseCase investigation) {
        this.executor = executor;
        this.investigation = investigation;
    }

    @Override
    public void dispatch(IncidentId id) {
        executor.execute(() -> investigation.investigate(id));
    }
}
