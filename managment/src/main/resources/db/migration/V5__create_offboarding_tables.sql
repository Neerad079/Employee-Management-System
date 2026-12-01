CREATE TABLE separation_request (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id        BIGINT       NOT NULL,
    reason             VARCHAR(500) NOT NULL,
    requested_last_day DATE         NOT NULL,
    approved_last_day  DATE         NULL,
    status             VARCHAR(30)  NOT NULL,
    hr_comment         VARCHAR(500) NULL,
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at         TIMESTAMP    NULL,

    CONSTRAINT pk_separation_request PRIMARY KEY (id),
    CONSTRAINT fk_separation_employee FOREIGN KEY (employee_id) REFERENCES employee (employee_id)
);

CREATE INDEX idx_separation_employee_status ON separation_request (employee_id, status);
CREATE INDEX idx_separation_status ON separation_request (status);

CREATE TABLE exit_task_template (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    title          VARCHAR(150) NOT NULL,
    description    VARCHAR(500) NULL,
    owner          VARCHAR(30)  NOT NULL,
    due_after_days INT          NOT NULL DEFAULT 0,

    CONSTRAINT pk_exit_task_template PRIMARY KEY (id)
);

CREATE TABLE exit_task (
    id                    BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id           BIGINT       NOT NULL,
    separation_request_id BIGINT       NOT NULL,
    title                 VARCHAR(150) NOT NULL,
    description           VARCHAR(500) NULL,
    owner                 VARCHAR(30)  NOT NULL,
    status                VARCHAR(30)  NOT NULL,
    due_date              DATE         NOT NULL,
    completed_at          TIMESTAMP    NULL,
    verified_by           BIGINT       NULL,

    CONSTRAINT pk_exit_task PRIMARY KEY (id),
    CONSTRAINT fk_exit_task_employee FOREIGN KEY (employee_id) REFERENCES employee (employee_id),
    CONSTRAINT fk_exit_task_separation FOREIGN KEY (separation_request_id) REFERENCES separation_request (id),
    CONSTRAINT fk_exit_task_verifier FOREIGN KEY (verified_by) REFERENCES users (id)
);

CREATE INDEX idx_exit_task_separation ON exit_task (separation_request_id);
CREATE INDEX idx_exit_task_employee ON exit_task (employee_id);

-- Default starter exit checklist templates (HR can edit or delete these anytime)
INSERT INTO exit_task_template (title, description, owner, due_after_days) VALUES
    ('Complete Knowledge Transfer & Handover', 'Document active projects, credentials handoff, and pending tasks for your team.', 'EMPLOYEE', 5),
    ('Complete Exit Interview Feedback', 'Submit exit survey and attend exit discussion with HR.', 'EMPLOYEE', 7),
    ('Collect Company Laptop & ID Badge', 'Verify return of laptop, charger, access card, and company equipment.', 'HR', 7),
    ('Revoke Email, VPN & Cloud Access', 'Disable corporate email, VPN, repository, and production access on final day.', 'HR', 7);
