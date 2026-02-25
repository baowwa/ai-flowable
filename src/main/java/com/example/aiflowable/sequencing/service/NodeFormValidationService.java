package com.example.aiflowable.sequencing.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class NodeFormValidationService {

    public Map<String, Object> validateAndNormalize(
        java.util.List<SequencingConfigService.NodeFieldTemplate> fieldTemplates,
        Map<String, Object> rawFields
    ) {
        Map<String, Object> input = rawFields == null ? Map.of() : rawFields;
        Map<String, SequencingConfigService.NodeFieldTemplate> templateMap = new LinkedHashMap<>();
        for (SequencingConfigService.NodeFieldTemplate template : fieldTemplates) {
            templateMap.put(template.fieldCode(), template);
        }

        for (SequencingConfigService.NodeFieldTemplate template : fieldTemplates) {
            boolean isComputedReadonlyField =
                Boolean.TRUE.equals(template.readonly())
                    && template.calcFormulaCode() != null
                    && !template.calcFormulaCode().isBlank();
            if (Boolean.TRUE.equals(template.required())) {
                if (isComputedReadonlyField) {
                    continue;
                }
                Object value = input.get(template.fieldCode());
                if (isBlank(value)) {
                    throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Missing required field: " + template.fieldCode()
                    );
                }
            }
        }

        Map<String, Object> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            SequencingConfigService.NodeFieldTemplate template = templateMap.get(entry.getKey());
            if (template == null) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unknown field for current node: " + entry.getKey()
                );
            }
            normalized.put(entry.getKey(), normalizeByType(entry.getValue(), template.fieldType(), template.fieldCode()));
        }
        return normalized;
    }

    private Object normalizeByType(Object value, String fieldType, String fieldCode) {
        if (value == null) {
            return null;
        }
        String type = fieldType == null ? "STRING" : fieldType.toUpperCase(Locale.ROOT);
        return switch (type) {
            case "STRING" -> String.valueOf(value).trim();
            case "INTEGER" -> normalizeInteger(value, fieldCode);
            case "DECIMAL" -> normalizeDecimal(value, fieldCode);
            case "DATETIME" -> normalizeDateTime(value, fieldCode);
            default -> throw new ResponseStatusException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Unsupported field type in configuration: " + fieldType
            );
        };
    }

    private Integer normalizeInteger(Object value, String fieldCode) {
        try {
            if (value instanceof Number number) {
                return number.intValue();
            }
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Field requires integer value: " + fieldCode
            );
        }
    }

    private BigDecimal normalizeDecimal(Object value, String fieldCode) {
        try {
            return new BigDecimal(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Field requires decimal value: " + fieldCode
            );
        }
    }

    private String normalizeDateTime(Object value, String fieldCode) {
        String input = String.valueOf(value).trim();
        if (input.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Field requires datetime value: " + fieldCode
            );
        }

        try {
            return Instant.parse(input).toString();
        } catch (DateTimeParseException ignore) {
            try {
                LocalDateTime localDateTime = LocalDateTime.parse(input);
                return localDateTime.toInstant(ZoneOffset.UTC).toString();
            } catch (DateTimeParseException ex) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Field requires ISO datetime value: " + fieldCode
                );
            }
        }
    }

    private boolean isBlank(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof String text) {
            return text.trim().isEmpty();
        }
        return false;
    }
}
