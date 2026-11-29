CREATE TABLE holiday (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    holiday_date DATE         NOT NULL,
    name         VARCHAR(150) NOT NULL,

    CONSTRAINT pk_holiday PRIMARY KEY (id),
    CONSTRAINT uk_holiday_date UNIQUE (holiday_date)
);

CREATE TABLE leave_type (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    name          VARCHAR(100) NOT NULL,
    yearly_quota  INT          NOT NULL,
    carry_forward BOOLEAN      NOT NULL DEFAULT FALSE,

    CONSTRAINT pk_leave_type PRIMARY KEY (id),
    CONSTRAINT uk_leave_type_name UNIQUE (name)
);

CREATE TABLE leave_balance (
    id            BIGINT NOT NULL AUTO_INCREMENT,
    employee_id   BIGINT NOT NULL,
    leave_type_id BIGINT NOT NULL,
    leave_year    INT    NOT NULL,
    allocated     INT    NOT NULL DEFAULT 0,
    used          INT    NOT NULL DEFAULT 0,

    CONSTRAINT pk_leave_balance PRIMARY KEY (id),
    CONSTRAINT uk_leave_balance_emp_type_year UNIQUE (employee_id, leave_type_id, leave_year),
    CONSTRAINT fk_leave_balance_employee FOREIGN KEY (employee_id) REFERENCES employee (employee_id),
    CONSTRAINT fk_leave_balance_type FOREIGN KEY (leave_type_id) REFERENCES leave_type (id)
);

CREATE INDEX idx_leave_balance_emp_year ON leave_balance (employee_id, leave_year);

CREATE TABLE leave_request (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    employee_id      BIGINT       NOT NULL,
    leave_type_id    BIGINT       NOT NULL,
    start_date       DATE         NOT NULL,
    end_date         DATE         NOT NULL,
    days             INT          NOT NULL,
    reason           VARCHAR(500) NOT NULL,
    status           VARCHAR(30)  NOT NULL,
    reviewed_by      BIGINT       NULL,
    reviewer_comment VARCHAR(500) NULL,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at      TIMESTAMP    NULL,

    CONSTRAINT pk_leave_request PRIMARY KEY (id),
    CONSTRAINT fk_leave_request_employee FOREIGN KEY (employee_id) REFERENCES employee (employee_id),
    CONSTRAINT fk_leave_request_type FOREIGN KEY (leave_type_id) REFERENCES leave_type (id),
    CONSTRAINT fk_leave_request_reviewer FOREIGN KEY (reviewed_by) REFERENCES users (id)
);

CREATE INDEX idx_leave_request_emp_status ON leave_request (employee_id, status);
CREATE INDEX idx_leave_request_status ON leave_request (status);
