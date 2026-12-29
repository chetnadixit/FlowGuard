CREATE TABLE projects (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id    BIGINT       NOT NULL REFERENCES users (id),
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Every upload adds a row, so old scan reports keep the exact file they were made from.
CREATE TABLE api_specs (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id  BIGINT       NOT NULL REFERENCES projects (id),
    file_name   VARCHAR(255) NOT NULL,
    content     TEXT         NOT NULL,
    uploaded_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- PostgreSQL does not index foreign keys by itself, and we search by both of these.
CREATE INDEX idx_projects_owner_id ON projects (owner_id);
CREATE INDEX idx_api_specs_project_id ON api_specs (project_id);
