-- Paths, names and types come from the uploaded file, so TEXT avoids guessing a maximum length.
CREATE TABLE endpoints (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    spec_id          BIGINT      NOT NULL REFERENCES api_specs (id),
    path             TEXT        NOT NULL,
    method           VARCHAR(10) NOT NULL,
    auth_requirement VARCHAR(10) NOT NULL,

    CONSTRAINT endpoints_auth_requirement_valid CHECK (auth_requirement IN ('REQUIRED', 'OPTIONAL', 'NONE'))
);

CREATE TABLE endpoint_parameters (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    endpoint_id BIGINT  NOT NULL REFERENCES endpoints (id),
    name        TEXT    NOT NULL,
    location    TEXT    NOT NULL,
    type        TEXT,
    required    BOOLEAN NOT NULL
);

CREATE INDEX idx_endpoints_spec_id ON endpoints (spec_id);
CREATE INDEX idx_endpoint_parameters_endpoint_id ON endpoint_parameters (endpoint_id);
