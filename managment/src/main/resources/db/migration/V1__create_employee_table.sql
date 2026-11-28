CREATE TABLE employee (
    employee_id   BIGINT         NOT NULL AUTO_INCREMENT,
    employee_code INT            NOT NULL,
    first_name    VARCHAR(100)   NOT NULL,
    last_name     VARCHAR(100)   NULL,
    email         VARCHAR(255)   NOT NULL,
    phone_no      VARCHAR(20)    NOT NULL,
    department    VARCHAR(100)   NOT NULL,
    designation   VARCHAR(100)   NOT NULL,
    salary        DECIMAL(12, 2) NOT NULL,
    joining_date  DATE           NOT NULL,
    status        VARCHAR(30)    NOT NULL,
    manager_id    BIGINT         NULL,
    exit_date     DATE           NULL,
    created_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_employee PRIMARY KEY (employee_id),
    CONSTRAINT uk_employee_code UNIQUE (employee_code),
    CONSTRAINT uk_employee_email UNIQUE (email),
    CONSTRAINT fk_employee_manager FOREIGN KEY (manager_id) REFERENCES employee (employee_id)
);

CREATE INDEX idx_employee_status ON employee (status);
CREATE INDEX idx_employee_department ON employee (department);
CREATE INDEX idx_employee_manager_id ON employee (manager_id);
