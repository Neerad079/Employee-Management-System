-- Phase 7: Weekly timesheets
--   project          : charge codes employees book hours against (HR-managed)
--   timesheet        : one sheet per employee per ISO week (Monday start), with an approval workflow
--   timesheet_entry  : individual lines — date, project, hours, work location, monetized / non-monetized

CREATE TABLE project (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    code                 VARCHAR(30)  NOT NULL,
    name                 VARCHAR(150) NOT NULL,
    client_name          VARCHAR(150) NULL,
    default_billing_type VARCHAR(20)  NOT NULL,
    active               BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_project PRIMARY KEY (id),
    CONSTRAINT uk_project_code UNIQUE (code)
);

CREATE TABLE timesheet (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id      BIGINT       NOT NULL,
    week_start       DATE         NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    submitted_at     TIMESTAMP    NULL,
    reviewed_by      BIGINT       NULL,
    reviewed_at      TIMESTAMP    NULL,
    reviewer_comment VARCHAR(500) NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_timesheet PRIMARY KEY (id),
    CONSTRAINT uk_timesheet_emp_week UNIQUE (employee_id, week_start),
    CONSTRAINT fk_timesheet_employee FOREIGN KEY (employee_id) REFERENCES employee (employee_id),
    CONSTRAINT fk_timesheet_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id)
);

CREATE INDEX idx_timesheet_week ON timesheet (week_start);
CREATE INDEX idx_timesheet_status ON timesheet (status);

CREATE TABLE timesheet_entry (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    timesheet_id  BIGINT       NOT NULL,
    project_id    BIGINT       NOT NULL,
    work_date     DATE         NOT NULL,
    hours         DECIMAL(4,2) NOT NULL,
    work_location VARCHAR(20)  NOT NULL,
    billing_type  VARCHAR(20)  NOT NULL,
    description   VARCHAR(300) NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_timesheet_entry PRIMARY KEY (id),
    CONSTRAINT fk_ts_entry_timesheet FOREIGN KEY (timesheet_id) REFERENCES timesheet (id) ON DELETE CASCADE,
    CONSTRAINT fk_ts_entry_project FOREIGN KEY (project_id) REFERENCES project (id)
);

CREATE INDEX idx_ts_entry_timesheet ON timesheet_entry (timesheet_id);
CREATE INDEX idx_ts_entry_work_date ON timesheet_entry (work_date);

-- Default internal charge codes so employees can log time on day one
INSERT INTO project (code, name, client_name, default_billing_type, active) VALUES
    ('INT-BENCH', 'Internal / Bench', 'Internal', 'NON_MONETIZED', TRUE),
    ('INT-LEARN', 'Training & Learning', 'Internal', 'NON_MONETIZED', TRUE);
