-- 社区门诊预约挂号系统表结构，兼容 H2（MySQL 模式）与 MySQL 8

CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    username    VARCHAR(50)  NOT NULL,
    password    VARCHAR(100) NOT NULL,
    role        VARCHAR(20)  NOT NULL,
    real_name   VARCHAR(50)  NOT NULL,
    phone       VARCHAR(20),
    email       VARCHAR(100),
    sex         VARCHAR(10),
    age         INT,
    id_card     VARCHAR(30),
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sys_user_username UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS department (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT,
    name        VARCHAR(50)   NOT NULL,
    code        VARCHAR(30)   NOT NULL,
    description VARCHAR(500),
    location    VARCHAR(100),
    reg_fee     DECIMAL(10,2) NOT NULL DEFAULT 10.00,
    sort_order  INT           NOT NULL DEFAULT 0,
    enabled     BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_department_code UNIQUE (code)
);

CREATE TABLE IF NOT EXISTS doctor (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id        BIGINT        NOT NULL,
    department_id  BIGINT        NOT NULL,
    title          VARCHAR(50),
    specialty      VARCHAR(200),
    introduction   VARCHAR(1000),
    enabled        BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_doctor_user UNIQUE (user_id)
);

CREATE TABLE IF NOT EXISTS visitor (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    relationship  VARCHAR(20)  NOT NULL,
    sex           VARCHAR(10),
    age           INT,
    phone         VARCHAR(20),
    id_card       VARCHAR(30),
    chronic_flag  BOOLEAN      NOT NULL DEFAULT FALSE,
    chronic_tags  VARCHAR(200),
    chronic_note  VARCHAR(300),
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS schedule_template (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    doctor_id      BIGINT      NOT NULL,
    department_id  BIGINT      NOT NULL,
    weekday        INT         NOT NULL,
    day_period     VARCHAR(10) NOT NULL,
    start_time     TIME        NOT NULL,
    end_time       TIME        NOT NULL,
    slot_minutes   INT         NOT NULL,
    capacity       INT         NOT NULL,
    enabled        BOOLEAN     NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_tpl_doctor_day UNIQUE (doctor_id, weekday, day_period)
);

CREATE TABLE IF NOT EXISTS clinic_schedule (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    doctor_id      BIGINT      NOT NULL,
    department_id  BIGINT      NOT NULL,
    template_id    BIGINT,
    work_date      DATE        NOT NULL,
    day_period     VARCHAR(10) NOT NULL,
    start_time     TIME        NOT NULL,
    end_time       TIME        NOT NULL,
    status         VARCHAR(20) NOT NULL,
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_schedule_doctor_day UNIQUE (doctor_id, work_date, day_period),
    INDEX idx_schedule_date (work_date, status)
);

CREATE TABLE IF NOT EXISTS clinic_slot (
    id            BIGINT PRIMARY KEY AUTO_INCREMENT,
    schedule_id   BIGINT  NOT NULL,
    slot_index    INT     NOT NULL,
    start_time    TIME    NOT NULL,
    end_time      TIME    NOT NULL,
    capacity      INT     NOT NULL,
    booked_count  INT     NOT NULL DEFAULT 0,
    version       INT     NOT NULL DEFAULT 0,
    CONSTRAINT uk_slot_index UNIQUE (schedule_id, slot_index),
    INDEX idx_slot_schedule (schedule_id)
);

CREATE TABLE IF NOT EXISTS appointment (
    id               BIGINT PRIMARY KEY AUTO_INCREMENT,
    appointment_no   VARCHAR(32)   NOT NULL,
    user_id          BIGINT        NOT NULL,
    visitor_id       BIGINT        NOT NULL,
    visitor_name     VARCHAR(50)   NOT NULL,
    visitor_sex      VARCHAR(10),
    visitor_age      INT,
    department_id    BIGINT        NOT NULL,
    doctor_id        BIGINT        NOT NULL,
    schedule_id      BIGINT        NOT NULL,
    slot_id          BIGINT        NOT NULL,
    work_date        DATE          NOT NULL,
    day_period       VARCHAR(10)   NOT NULL,
    visit_time       TIME          NOT NULL,
    visit_end_time   TIME          NOT NULL,
    queue_no         INT,
    status           VARCHAR(20)   NOT NULL,
    pay_status       VARCHAR(20)   NOT NULL,
    reg_fee          DECIMAL(10,2) NOT NULL,
    hold_expire_at   DATETIME,
    paid_at          DATETIME,
    check_in_at      DATETIME,
    called_at        DATETIME,
    finished_at      DATETIME,
    passed           BOOLEAN       NOT NULL DEFAULT FALSE,
    chronic_revisit  BOOLEAN       NOT NULL DEFAULT FALSE,
    chronic_tags     VARCHAR(200),
    symptom_text     VARCHAR(1000),
    urgency          VARCHAR(20),
    diagnosis        VARCHAR(1000),
    follow_up_date   DATE,
    cancel_reason    VARCHAR(300),
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_appointment_no UNIQUE (appointment_no),
    INDEX idx_appt_user (user_id, work_date),
    INDEX idx_appt_doctor_date (doctor_id, work_date, status),
    INDEX idx_appt_visitor (visitor_id, status, work_date),
    INDEX idx_appt_status_hold (status, hold_expire_at)
);

CREATE TABLE IF NOT EXISTS payment_order (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    appointment_id  BIGINT        NOT NULL,
    amount          DECIMAL(10,2) NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    channel         VARCHAR(20)   NOT NULL,
    paid_at         DATETIME,
    refund_at       DATETIME,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_payment_appt UNIQUE (appointment_id)
);

CREATE TABLE IF NOT EXISTS no_show_record (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    appointment_id  BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL,
    visitor_id      BIGINT       NOT NULL,
    doctor_id       BIGINT       NOT NULL,
    department_id   BIGINT       NOT NULL,
    work_date       DATE         NOT NULL,
    reason          VARCHAR(300),
    recorded_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_noshow_visitor (visitor_id, work_date),
    INDEX idx_noshow_user (user_id, work_date)
);

CREATE TABLE IF NOT EXISTS clinic_message (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id         BIGINT        NOT NULL,
    appointment_id  BIGINT,
    type            VARCHAR(30)   NOT NULL,
    title           VARCHAR(100)  NOT NULL,
    content         VARCHAR(1000) NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    read_flag       BOOLEAN       NOT NULL DEFAULT FALSE,
    plan_time       DATETIME      NOT NULL,
    sent_time       DATETIME,
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_msg_due (status, plan_time),
    INDEX idx_msg_user (user_id, created_at)
);

CREATE TABLE IF NOT EXISTS triage_rule (
    id             BIGINT PRIMARY KEY AUTO_INCREMENT,
    keyword        VARCHAR(50) NOT NULL,
    department_id  BIGINT,
    weight         INT         NOT NULL DEFAULT 10,
    urgency        VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    red_flag       BOOLEAN     NOT NULL DEFAULT FALSE,
    min_age        INT,
    max_age        INT,
    sex            VARCHAR(10),
    enabled        BOOLEAN     NOT NULL DEFAULT TRUE,
    advice         VARCHAR(300)
);
