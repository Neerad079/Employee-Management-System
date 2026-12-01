CREATE TABLE onboarding_task_template (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    title          VARCHAR(150) NOT NULL,
    description    VARCHAR(500) NULL,
    owner          VARCHAR(30)  NOT NULL,
    due_after_days INT          NOT NULL DEFAULT 0,

    CONSTRAINT pk_onboarding_task_template PRIMARY KEY (id)
);

CREATE TABLE onboarding_task (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id  BIGINT       NOT NULL,
    title        VARCHAR(150) NOT NULL,
    description  VARCHAR(500) NULL,
    owner        VARCHAR(30)  NOT NULL,
    status       VARCHAR(30)  NOT NULL,
    due_date     DATE         NOT NULL,
    completed_at TIMESTAMP    NULL,
    verified_by  BIGINT       NULL,

    CONSTRAINT pk_onboarding_task PRIMARY KEY (id),
    CONSTRAINT fk_onboarding_task_employee FOREIGN KEY (employee_id) REFERENCES employee (employee_id),
    CONSTRAINT fk_onboarding_task_verifier FOREIGN KEY (verified_by) REFERENCES users (id)
);

CREATE INDEX idx_onboarding_task_employee ON onboarding_task (employee_id);
CREATE INDEX idx_onboarding_task_emp_status ON onboarding_task (employee_id, status);

-- Default starter onboarding templates (HR can edit or delete these anytime)
INSERT INTO onboarding_task_template (title, description, owner, due_after_days) VALUES
    ('Sign Offer Letter & NDA', 'Review and sign your employment agreement and confidentiality policy.', 'EMPLOYEE', 1),
    ('Submit KYC & Identity Documents', 'Upload government ID, address proof, and bank details for payroll setup.', 'EMPLOYEE', 3),
    ('Provision Work Laptop & Email', 'Issue company laptop, corporate email, and VPN credentials.', 'HR', 2),
    ('Complete HR Orientation Session', 'Attend company policy walkthrough, benefits overview, and leave guidelines.', 'HR', 5);
