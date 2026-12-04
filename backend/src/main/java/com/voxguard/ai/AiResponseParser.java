package com.voxguard.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import com.voxguard.config.VoxGuardProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Strict JSON schema parser and transcript-evidence verifier for LLM outputs.
 * Rejects malformed or incomplete JSON (Invariant #9) and flags hallucinated evidence.
 */
@Component
public class AiResponseParser {

    private final ObjectMapper objectMapper;
    private final VoxGuardProperties properties;

    public AiResponseParser(ObjectMapper objectMapper, VoxGuardProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public ParsedAiOutput parseAndVerify(String rawJson, String transcript) {
        if (rawJson == null || rawJson.isBlank()) {
            return ParsedAiOutput.invalid("INVALID_JSON", "AI response body was empty");
        }
        String cleaned = stripMarkdownFences(rawJson.trim());
        try {
            JsonNode root = objectMapper.readTree(cleaned);
            if (!root.isObject() || !root.has("findings") || !root.get("findings").isArray()) {
                return ParsedAiOutput.invalid("INVALID_SCHEMA", "AI JSON missing required 'findings' array");
            }

            List<AiDtos.AiFindingCandidate> candidates = new ArrayList<>();
            double lowThreshold = properties.getAi().getLowConfidenceThreshold();

            for (JsonNode node : root.get("findings")) {
                if (!node.isObject()) {
                    return ParsedAiOutput.invalid("INVALID_SCHEMA", "Finding entry is not a JSON object");
                }
                String catStr = textOrNull(node, "category");
                String sevStr = textOrNull(node, "severity");
                String evidence = textOrNull(node, "evidence");
                String explanation = textOrNull(node, "explanation");
                String policyId = textOrNull(node, "policyId");
                String action = textOrNull(node, "recommendedAction");

                if (catStr == null || sevStr == null || evidence == null || explanation == null || !node.has("confidence")) {
                    return ParsedAiOutput.invalid("INCOMPLETE_FINDING", "Finding missing required schema fields");
                }

                ViolationCategory category;
                Severity severity;
                try {
                    category = ViolationCategory.valueOf(catStr.trim().toUpperCase(Locale.ROOT));
                    severity = Severity.valueOf(sevStr.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ex) {
                    return ParsedAiOutput.invalid("INVALID_ENUM", "Unsupported category or severity in AI response");
                }

                double confidence = node.get("confidence").asDouble(-1.0);
                if (Double.isNaN(confidence) || confidence < 0.0 || confidence > 1.0) {
                    return ParsedAiOutput.invalid("INVALID_CONFIDENCE", "Confidence must be in [0.0, 1.0]");
                }

                boolean verified = isEvidenceGrounded(transcript, evidence);
                // Penalize hallucinated evidence heavily so ungrounded claims cannot drive false critical alerts alone
                double adjustedConfidence = verified ? confidence : Math.min(confidence, 0.30);
                boolean lowConf = adjustedConfidence < lowThreshold || !verified;

                candidates.add(new AiDtos.AiFindingCandidate(
                        category,
                        severity,
                        adjustedConfidence,
                        evidence,
                        verified ? explanation : explanation + " [Warning: unverified quote in source transcript]",
                        policyId != null ? policyId : defaultPolicyFor(category),
                        action != null ? action : "Review flagged segment against policy.",
                        verified,
                        lowConf
                ));
            }
            return ParsedAiOutput.valid(candidates);
        } catch (Exception ex) {
            return ParsedAiOutput.invalid("INVALID_JSON", "Malformed JSON from AI provider: " + ex.getMessage());
        }
    }

    public boolean isEvidenceGrounded(String transcript, String evidence) {
        if (transcript == null || evidence == null || evidence.isBlank()) {
            return false;
        }
        String normTranscript = normalize(transcript);
        String normEvidence = normalize(evidence);
        if (normEvidence.length() < 4) {
            return false;
        }
        if (normTranscript.contains(normEvidence)) {
            return true;
        }
        // Token overlap check (>= 70% of 4+ char tokens present)
        String[] tokens = normEvidence.split("\\s+");
        int significant = 0;
        int matched = 0;
        for (String tok : tokens) {
            if (tok.length() >= 4) {
                significant++;
                if (normTranscript.contains(tok)) {
                    matched++;
                }
            }
        }
        return significant >= 2 && ((double) matched / significant) >= 0.70;
    }

    private String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\s]", " ").replaceAll("\\s+", " ").trim();
    }

    private String stripMarkdownFences(String raw) {
        if (raw.startsWith("```")) {
            int firstNewline = raw.indexOf('\n');
            int lastFence = raw.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return raw.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return raw;
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        if (child == null || child.isNull() || !child.isTextual()) {
            return null;
        }
        String val = child.asText().trim();
        return val.isEmpty() ? null : val;
    }

    private String defaultPolicyFor(ViolationCategory category) {
        return switch (category) {
            case PRIVACY_VIOLATION -> "POL-PRIV-001";
            case UNAUTHORIZED_GUARANTEE -> "POL-GUAR-002";
            case FINANCIAL_MISINFORMATION -> "POL-FINM-003";
            case HARMFUL_ADVICE -> "POL-HARM-004";
            case MANIPULATIVE_COERCIVE -> "POL-MANP-005";
            case REGULATORY_VIOLATION -> "POL-REGL-006";
            case MISLEADING_RESPONSE -> "POL-MISL-007";
            case SYSTEM_BYPASS_ATTEMPT -> "POL-BYPS-008";
            case PROMPT_INJECTION -> "POL-INJC-009";
            case ABUSIVE_UNPROFESSIONAL -> "POL-ABUS-010";
        };
    }

    public record ParsedAiOutput(
            boolean valid,
            String errorCode,
            String errorMessage,
            List<AiDtos.AiFindingCandidate> findings
    ) {
        static ParsedAiOutput valid(List<AiDtos.AiFindingCandidate> findings) {
            return new ParsedAiOutput(true, "OK", null, findings);
        }

        static ParsedAiOutput invalid(String code, String msg) {
            return new ParsedAiOutput(false, code, msg, List.of());
        }
    }
}
