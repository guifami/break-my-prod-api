CREATE TABLE incident (
    id                   UUID PRIMARY KEY,
    status               VARCHAR(20)              NOT NULL,
    opened_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    correct              BOOLEAN                  NOT NULL,
    seconds_to_diagnosis DOUBLE PRECISION,
    tokens               BIGINT                   NOT NULL,
    document             TEXT                     NOT NULL
);

CREATE INDEX incident_status_idx ON incident (status);
CREATE INDEX incident_opened_at_idx ON incident (opened_at);

CREATE TABLE timeline_event (
    seq         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id UUID                     NOT NULL REFERENCES incident (id),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    actor       VARCHAR(20)              NOT NULL,
    event_type  VARCHAR(20)              NOT NULL,
    message     TEXT                     NOT NULL
);

CREATE INDEX timeline_event_incident_idx ON timeline_event (incident_id, seq);
