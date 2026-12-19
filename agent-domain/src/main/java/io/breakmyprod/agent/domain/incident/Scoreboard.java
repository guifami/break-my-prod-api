package io.breakmyprod.agent.domain.incident;

/** Public track record of the agents, measured against what visitors really broke. */
public record Scoreboard(long investigated, long correct, long resolved, double averageSecondsToDiagnosis,
                         long tokens) {

    public double accuracy() {
        return investigated == 0 ? 0 : (double) correct / investigated;
    }
}
