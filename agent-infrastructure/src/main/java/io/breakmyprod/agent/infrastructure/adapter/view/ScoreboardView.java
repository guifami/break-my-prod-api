package io.breakmyprod.agent.infrastructure.adapter.view;

import io.breakmyprod.agent.domain.incident.Scoreboard;

public record ScoreboardView(long investigated, long correct, long resolved, double accuracy,
                             double averageSecondsToDiagnosis, long tokens) {

    public static ScoreboardView of(Scoreboard scoreboard) {
        return new ScoreboardView(scoreboard.investigated(), scoreboard.correct(), scoreboard.resolved(),
                scoreboard.accuracy(), scoreboard.averageSecondsToDiagnosis(), scoreboard.tokens());
    }
}
