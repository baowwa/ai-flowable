package com.example.aiflowable.sequencing.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class FormulaEngineService {

    private static final String PCR_LIBRARY_MOLAR_V1 = "PCR_LIBRARY_MOLAR_V1";
    private static final BigDecimal ONE_MILLION = new BigDecimal("1000000");
    private static final BigDecimal MOLECULAR_WEIGHT_BASE = new BigDecimal("660");
    private static final BigDecimal DEFAULT_AMPLICON_LENGTH = new BigDecimal("1000");

    private final SequencingConfigService configService;

    public FormulaEngineService(SequencingConfigService configService) {
        this.configService = configService;
    }

    public Map<String, Object> compute(
        java.util.List<SequencingConfigService.NodeFieldTemplate> fieldTemplates,
        Map<String, Object> normalizedFields
    ) {
        Map<String, Object> computed = new LinkedHashMap<>();
        for (SequencingConfigService.NodeFieldTemplate template : fieldTemplates) {
            if (template.calcFormulaCode() == null || template.calcFormulaCode().isBlank()) {
                continue;
            }
            String formulaCode = template.calcFormulaCode().trim();
            if (!configService.isFormulaActive(formulaCode)) {
                throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Formula is not active: " + formulaCode
                );
            }

            BigDecimal value = switch (formulaCode) {
                case PCR_LIBRARY_MOLAR_V1 -> computePcrLibraryMolar(normalizedFields);
                default -> throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "Unsupported formula in configuration: " + formulaCode
                );
            };
            computed.put(template.fieldCode(), value);
        }
        return computed;
    }

    private BigDecimal computePcrLibraryMolar(Map<String, Object> normalizedFields) {
        BigDecimal digestionConcentration = readDecimal(normalizedFields, "post_digestion_concentration");
        if (digestionConcentration == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Field post_digestion_concentration is required for PCR_LIBRARY_MOLAR_V1"
            );
        }
        BigDecimal ampliconLength = readDecimal(normalizedFields, "amplicon_length_bp");
        if (ampliconLength == null || ampliconLength.compareTo(BigDecimal.ZERO) <= 0) {
            ampliconLength = DEFAULT_AMPLICON_LENGTH;
        }

        BigDecimal denominator = MOLECULAR_WEIGHT_BASE.multiply(ampliconLength);
        if (denominator.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid denominator for formula calculation");
        }

        return digestionConcentration
            .multiply(ONE_MILLION)
            .divide(denominator, 6, RoundingMode.HALF_UP)
            .stripTrailingZeros();
    }

    private BigDecimal readDecimal(Map<String, Object> fields, String key) {
        Object value = fields.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        try {
            return new BigDecimal(String.valueOf(value));
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field requires decimal value: " + key);
        }
    }
}
