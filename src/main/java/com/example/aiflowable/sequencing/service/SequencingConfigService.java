package com.example.aiflowable.sequencing.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class SequencingConfigService {

    private final JdbcTemplate jdbcTemplate;

    public SequencingConfigService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ProcessTemplate> listActiveProcesses() {
        String sql = """
            SELECT process_code, process_name
            FROM seq_process_template
            WHERE active = 1
            ORDER BY process_code
            """;
        return jdbcTemplate.query(
            sql,
            (rs, rowNum) -> new ProcessTemplate(
                rs.getString("process_code"),
                rs.getString("process_name")
            )
        );
    }

    public List<SampleTypeTemplate> listActiveSampleTypes(String processCode) {
        String sql = """
            SELECT process_code, sample_type_code, sample_type_name
            FROM seq_sample_type_template
            WHERE process_code = ?
              AND active = 1
            ORDER BY sample_type_code
            """;
        return jdbcTemplate.query(
            sql,
            (rs, rowNum) -> new SampleTypeTemplate(
                rs.getString("process_code"),
                rs.getString("sample_type_code"),
                rs.getString("sample_type_name")
            ),
            processCode
        );
    }

    public boolean isProcessActive(String processCode) {
        String sql = """
            SELECT COUNT(1)
            FROM seq_process_template
            WHERE process_code = ?
              AND active = 1
            """;
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, processCode);
        return count != null && count > 0;
    }

    public boolean isSampleTypeActive(String processCode, String sampleTypeCode) {
        String sql = """
            SELECT COUNT(1)
            FROM seq_sample_type_template
            WHERE process_code = ?
              AND sample_type_code = ?
              AND active = 1
            """;
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, processCode, sampleTypeCode);
        return count != null && count > 0;
    }

    public List<NodeTemplate> listEnabledNodes(String processCode, String sampleTypeCode) {
        String sql = """
            SELECT id, process_code, sample_type_code, node_code, node_name, node_order
            FROM seq_node_template
            WHERE process_code = ?
              AND sample_type_code = ?
              AND enabled = 1
            ORDER BY node_order
            """;
        return jdbcTemplate.query(
            sql,
            (rs, rowNum) -> new NodeTemplate(
                rs.getLong("id"),
                rs.getString("process_code"),
                rs.getString("sample_type_code"),
                rs.getString("node_code"),
                rs.getString("node_name"),
                rs.getInt("node_order")
            ),
            processCode,
            sampleTypeCode
        );
    }

    public String findNodeName(String processCode, String sampleTypeCode, String nodeCode) {
        String sql = """
            SELECT node_name
            FROM seq_node_template
            WHERE process_code = ?
              AND sample_type_code = ?
              AND node_code = ?
              AND enabled = 1
            LIMIT 1
            """;
        List<String> values = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("node_name"), processCode, sampleTypeCode, nodeCode);
        return values.isEmpty() ? null : values.get(0);
    }

    public List<NodeFieldTemplate> listNodeFieldTemplates(String processCode, String sampleTypeCode, String nodeCode) {
        String sql = """
            SELECT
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
            FROM seq_node_field_template
            WHERE process_code = ?
              AND sample_type_code = ?
              AND node_code = ?
            ORDER BY id
            """;
        return jdbcTemplate.query(
            sql,
            (rs, rowNum) -> new NodeFieldTemplate(
                rs.getString("process_code"),
                rs.getString("sample_type_code"),
                rs.getString("node_code"),
                rs.getString("field_code"),
                rs.getString("field_label"),
                rs.getString("field_type"),
                rs.getBoolean("required"),
                rs.getBoolean("readonly"),
                rs.getString("calc_formula_code"),
                rs.getString("unit")
            ),
            processCode,
            sampleTypeCode,
            nodeCode
        );
    }

    public boolean isFormulaActive(String formulaCode) {
        String sql = """
            SELECT COUNT(1)
            FROM seq_formula_template
            WHERE formula_code = ?
              AND active = 1
            """;
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, formulaCode);
        return count != null && count > 0;
    }

    public Map<String, List<SampleTypeTemplate>> listActiveSampleTypesByProcess() {
        List<SampleTypeTemplate> allSampleTypes = jdbcTemplate.query(
            """
            SELECT process_code, sample_type_code, sample_type_name
            FROM seq_sample_type_template
            WHERE active = 1
            ORDER BY process_code, sample_type_code
            """,
            (rs, rowNum) -> new SampleTypeTemplate(
                rs.getString("process_code"),
                rs.getString("sample_type_code"),
                rs.getString("sample_type_name")
            )
        );
        Map<String, List<SampleTypeTemplate>> grouped = new LinkedHashMap<>();
        for (SampleTypeTemplate sampleType : allSampleTypes) {
            grouped.computeIfAbsent(sampleType.processCode(), key -> new java.util.ArrayList<>()).add(sampleType);
        }
        return grouped;
    }

    public record ProcessTemplate(
        String processCode,
        String processName
    ) {
    }

    public record SampleTypeTemplate(
        String processCode,
        String sampleTypeCode,
        String sampleTypeName
    ) {
    }

    public record NodeTemplate(
        Long id,
        String processCode,
        String sampleTypeCode,
        String nodeCode,
        String nodeName,
        Integer nodeOrder
    ) {
    }

    public record NodeFieldTemplate(
        String processCode,
        String sampleTypeCode,
        String nodeCode,
        String fieldCode,
        String fieldLabel,
        String fieldType,
        Boolean required,
        Boolean readonly,
        String calcFormulaCode,
        String unit
    ) {
    }
}
