INSERT INTO seq_process_template (process_code, process_name, active)
VALUES
    ('WHOLE_PLASMID', 'Whole Plasmid Sequencing', 1),
    ('PCR_PRODUCT', 'PCR Product Sequencing', 1)
ON DUPLICATE KEY UPDATE
    process_name = VALUES(process_name),
    active = VALUES(active);

INSERT INTO seq_sample_type_template (process_code, sample_type_code, sample_type_name, active)
VALUES
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'Plate or Broth Sample', 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'Direct Broth', 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'Plasmid DNA Sample', 1),
    ('PCR_PRODUCT', 'PCR_RAW', 'PCR Product Raw', 1),
    ('PCR_PRODUCT', 'PCR_PURIFIED', 'PCR Product Purified', 1)
ON DUPLICATE KEY UPDATE
    sample_type_name = VALUES(sample_type_name),
    active = VALUES(active);

INSERT INTO seq_formula_template (formula_code, formula_name, expression_or_strategy, active)
VALUES
    (
        'PCR_LIBRARY_MOLAR_V1',
        'PCR Library Molar Concentration V1',
        'molar_nM = post_digestion_concentration_ng_ul * 1000000 / (660 * amplicon_length_bp); default amplicon_length_bp=1000',
        1
    )
ON DUPLICATE KEY UPDATE
    formula_name = VALUES(formula_name),
    expression_or_strategy = VALUES(expression_or_strategy),
    active = VALUES(active);

INSERT INTO seq_node_template (
    process_code,
    sample_type_code,
    node_code,
    node_name,
    node_order,
    enabled
)
VALUES
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SHAKE_CULTURE', 'Shake Culture', 1, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'NUCLEIC_ACID_EXTRACTION', 'Nucleic Acid Extraction', 2, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SAMPLE_PRETREATMENT', 'Sample Pretreatment', 3, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'LIBRARY_PREPARATION', 'Library Preparation', 4, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'ON_MACHINE_SEQUENCING', 'On-machine Sequencing', 5, 1),

    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'NUCLEIC_ACID_EXTRACTION', 'Nucleic Acid Extraction', 1, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'SAMPLE_PRETREATMENT', 'Sample Pretreatment', 2, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'LIBRARY_PREPARATION', 'Library Preparation', 3, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'ON_MACHINE_SEQUENCING', 'On-machine Sequencing', 4, 1),

    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'SAMPLE_PRETREATMENT', 'Sample Pretreatment', 1, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'LIBRARY_PREPARATION', 'Library Preparation', 2, 1),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'ON_MACHINE_SEQUENCING', 'On-machine Sequencing', 3, 1),

    ('PCR_PRODUCT', 'PCR_RAW', 'SAMPLE_PRETREATMENT', 'Sample Pretreatment', 1, 1),
    ('PCR_PRODUCT', 'PCR_RAW', 'LIBRARY_PREPARATION', 'Library Preparation', 2, 1),
    ('PCR_PRODUCT', 'PCR_RAW', 'SEQUENCING_COMPLEX_PREP_PURIFICATION', 'Sequencing Complex Prep and Purification', 3, 1),
    ('PCR_PRODUCT', 'PCR_RAW', 'ON_MACHINE_SEQUENCING', 'On-machine Sequencing', 4, 1),

    ('PCR_PRODUCT', 'PCR_PURIFIED', 'LIBRARY_PREPARATION', 'Library Preparation', 1, 1),
    ('PCR_PRODUCT', 'PCR_PURIFIED', 'SEQUENCING_COMPLEX_PREP_PURIFICATION', 'Sequencing Complex Prep and Purification', 2, 1),
    ('PCR_PRODUCT', 'PCR_PURIFIED', 'ON_MACHINE_SEQUENCING', 'On-machine Sequencing', 3, 1)
ON DUPLICATE KEY UPDATE
    node_name = VALUES(node_name),
    node_order = VALUES(node_order),
    enabled = VALUES(enabled);

INSERT INTO seq_node_field_template (
    process_code,
    sample_type_code,
    node_code,
    field_code,
    field_label,
    field_type,
    required,
    readonly,
    calc_formula_code,
    unit
)
VALUES
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SHAKE_CULTURE', 'plate48_no', '48-well plate number', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SHAKE_CULTURE', 'plate48_well_no', '48-well plate hole', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SHAKE_CULTURE', 'shake_start_time', 'Shake start time', 'DATETIME', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SHAKE_CULTURE', 'shake_end_time', 'Shake end time', 'DATETIME', 1, 0, NULL, NULL),

    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'NUCLEIC_ACID_EXTRACTION', 'plate96_no', '96-well plate number', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'NUCLEIC_ACID_EXTRACTION', 'plate96_well_no', '96-well plate hole', 'STRING', 1, 0, NULL, NULL),

    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SAMPLE_PRETREATMENT', 'nucleic_acid_concentration', 'Nucleic acid concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'SAMPLE_PRETREATMENT', 'supplement_ddh2o', 'Supplement ddH2O', 'DECIMAL', 1, 0, NULL, 'uL'),

    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'LIBRARY_PREPARATION', 'barcode', 'Barcode', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'LIBRARY_PREPARATION', 'end_repair_product_concentration', 'End repair product concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'LIBRARY_PREPARATION', 'sequencing_library_concentration', 'Sequencing library concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_FULL', 'LIBRARY_PREPARATION', 'sequencing_library_volume', 'Sequencing library volume', 'DECIMAL', 1, 0, NULL, 'uL'),

    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'NUCLEIC_ACID_EXTRACTION', 'plate96_no', '96-well plate number', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'NUCLEIC_ACID_EXTRACTION', 'plate96_well_no', '96-well plate hole', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'SAMPLE_PRETREATMENT', 'nucleic_acid_concentration', 'Nucleic acid concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'SAMPLE_PRETREATMENT', 'supplement_ddh2o', 'Supplement ddH2O', 'DECIMAL', 1, 0, NULL, 'uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'LIBRARY_PREPARATION', 'barcode', 'Barcode', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'LIBRARY_PREPARATION', 'end_repair_product_concentration', 'End repair product concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'LIBRARY_PREPARATION', 'sequencing_library_concentration', 'Sequencing library concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_DIRECT_BROTH', 'LIBRARY_PREPARATION', 'sequencing_library_volume', 'Sequencing library volume', 'DECIMAL', 1, 0, NULL, 'uL'),

    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'SAMPLE_PRETREATMENT', 'nucleic_acid_concentration', 'Nucleic acid concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'SAMPLE_PRETREATMENT', 'supplement_ddh2o', 'Supplement ddH2O', 'DECIMAL', 1, 0, NULL, 'uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'LIBRARY_PREPARATION', 'barcode', 'Barcode', 'STRING', 1, 0, NULL, NULL),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'LIBRARY_PREPARATION', 'end_repair_product_concentration', 'End repair product concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'LIBRARY_PREPARATION', 'sequencing_library_concentration', 'Sequencing library concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('WHOLE_PLASMID', 'WHOLE_PLASMID_PLASMID_DNA', 'LIBRARY_PREPARATION', 'sequencing_library_volume', 'Sequencing library volume', 'DECIMAL', 1, 0, NULL, 'uL'),

    ('PCR_PRODUCT', 'PCR_RAW', 'LIBRARY_PREPARATION', 'pooling_product_concentration', 'Pooling product concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('PCR_PRODUCT', 'PCR_RAW', 'LIBRARY_PREPARATION', 'post_digestion_concentration', 'Post digestion concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('PCR_PRODUCT', 'PCR_RAW', 'LIBRARY_PREPARATION', 'library_molar_concentration', 'Library molar concentration', 'DECIMAL', 1, 1, 'PCR_LIBRARY_MOLAR_V1', 'nM'),
    ('PCR_PRODUCT', 'PCR_RAW', 'LIBRARY_PREPARATION', 'amplicon_length_bp', 'Amplicon length', 'INTEGER', 0, 0, NULL, 'bp'),
    ('PCR_PRODUCT', 'PCR_RAW', 'SEQUENCING_COMPLEX_PREP_PURIFICATION', 'complex_input_volume', 'Input volume for sequencing complex', 'DECIMAL', 1, 0, NULL, 'uL'),

    ('PCR_PRODUCT', 'PCR_PURIFIED', 'LIBRARY_PREPARATION', 'pooling_product_concentration', 'Pooling product concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('PCR_PRODUCT', 'PCR_PURIFIED', 'LIBRARY_PREPARATION', 'post_digestion_concentration', 'Post digestion concentration', 'DECIMAL', 1, 0, NULL, 'ng/uL'),
    ('PCR_PRODUCT', 'PCR_PURIFIED', 'LIBRARY_PREPARATION', 'library_molar_concentration', 'Library molar concentration', 'DECIMAL', 1, 1, 'PCR_LIBRARY_MOLAR_V1', 'nM'),
    ('PCR_PRODUCT', 'PCR_PURIFIED', 'LIBRARY_PREPARATION', 'amplicon_length_bp', 'Amplicon length', 'INTEGER', 0, 0, NULL, 'bp'),
    ('PCR_PRODUCT', 'PCR_PURIFIED', 'SEQUENCING_COMPLEX_PREP_PURIFICATION', 'complex_input_volume', 'Input volume for sequencing complex', 'DECIMAL', 1, 0, NULL, 'uL')
ON DUPLICATE KEY UPDATE
    field_label = VALUES(field_label),
    field_type = VALUES(field_type),
    required = VALUES(required),
    readonly = VALUES(readonly),
    calc_formula_code = VALUES(calc_formula_code),
    unit = VALUES(unit);
