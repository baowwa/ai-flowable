CREATE TABLE IF NOT EXISTS seq_process_template (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_code VARCHAR(64) NOT NULL,
    process_name VARCHAR(128) NOT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_seq_process_template_process_code (process_code)
);

CREATE TABLE IF NOT EXISTS seq_sample_type_template (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_code VARCHAR(64) NOT NULL,
    sample_type_code VARCHAR(64) NOT NULL,
    sample_type_name VARCHAR(128) NOT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_seq_sample_type_template_process_sample (process_code, sample_type_code)
);

CREATE TABLE IF NOT EXISTS seq_node_template (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_code VARCHAR(64) NOT NULL,
    sample_type_code VARCHAR(64) NOT NULL,
    node_code VARCHAR(64) NOT NULL,
    node_name VARCHAR(128) NOT NULL,
    node_order INT NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_seq_node_template_process_sample_node (process_code, sample_type_code, node_code),
    UNIQUE KEY uk_seq_node_template_process_sample_order (process_code, sample_type_code, node_order)
);

CREATE TABLE IF NOT EXISTS seq_node_field_template (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    process_code VARCHAR(64) NOT NULL,
    sample_type_code VARCHAR(64) NOT NULL,
    node_code VARCHAR(64) NOT NULL,
    field_code VARCHAR(64) NOT NULL,
    field_label VARCHAR(128) NOT NULL,
    field_type VARCHAR(32) NOT NULL,
    required TINYINT(1) NOT NULL DEFAULT 0,
    readonly TINYINT(1) NOT NULL DEFAULT 0,
    calc_formula_code VARCHAR(64) NULL,
    unit VARCHAR(32) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_seq_node_field_template_process_sample_node_field (
        process_code,
        sample_type_code,
        node_code,
        field_code
    )
);

CREATE TABLE IF NOT EXISTS seq_formula_template (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    formula_code VARCHAR(64) NOT NULL,
    formula_name VARCHAR(128) NOT NULL,
    expression_or_strategy VARCHAR(512) NOT NULL,
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_seq_formula_template_formula_code (formula_code)
);

CREATE TABLE IF NOT EXISTS seq_case_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_no VARCHAR(64) NOT NULL,
    process_code VARCHAR(64) NOT NULL,
    sample_type_code VARCHAR(64) NOT NULL,
    flowable_process_instance_id VARCHAR(64) NULL,
    status VARCHAR(32) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    current_node_code VARCHAR(64) NULL,
    created_by VARCHAR(64) NOT NULL,
    biz_ref VARCHAR(128) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    completed_at TIMESTAMP NULL,
    UNIQUE KEY uk_seq_case_instance_case_no (case_no),
    UNIQUE KEY uk_seq_case_instance_process_instance (flowable_process_instance_id),
    KEY idx_seq_case_instance_status (status),
    KEY idx_seq_case_instance_process_sample (process_code, sample_type_code)
);

CREATE TABLE IF NOT EXISTS seq_node_instance (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id BIGINT NOT NULL,
    node_code VARCHAR(64) NOT NULL,
    node_name VARCHAR(128) NOT NULL,
    node_order INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    task_id VARCHAR(64) NULL,
    operator_id VARCHAR(64) NULL,
    started_at TIMESTAMP NULL,
    completed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_seq_node_instance_case_node (case_id, node_code),
    UNIQUE KEY uk_seq_node_instance_case_order (case_id, node_order),
    KEY idx_seq_node_instance_case_status (case_id, status),
    CONSTRAINT fk_seq_node_instance_case FOREIGN KEY (case_id) REFERENCES seq_case_instance (id)
);

CREATE TABLE IF NOT EXISTS seq_node_form_data (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    case_id BIGINT NOT NULL,
    node_instance_id BIGINT NOT NULL,
    node_code VARCHAR(64) NOT NULL,
    operator_id VARCHAR(64) NOT NULL,
    form_data_json LONGTEXT NOT NULL,
    computed_data_json LONGTEXT NULL,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_seq_node_form_data_case_node (case_id, node_code),
    CONSTRAINT fk_seq_node_form_data_case FOREIGN KEY (case_id) REFERENCES seq_case_instance (id),
    CONSTRAINT fk_seq_node_form_data_node_instance FOREIGN KEY (node_instance_id) REFERENCES seq_node_instance (id)
);
