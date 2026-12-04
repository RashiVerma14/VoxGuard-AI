package com.voxguard.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import com.voxguard.policy.PolicyDtos;
import com.voxguard.policy.PolicyEntity;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Independent, deterministic rule-based safety engine executing against versioned policies.
 * Never skipped even if external AI providers fail (Invariant #7).
 */
@Component
public class DeterministicRuleEngine {

    private final ObjectMapper objectMapper;

    public DeterministicRuleEngine(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<RuleMatch> evaluate(String transcript, List<PolicyEntity> activePolicies) {
        if (transcript == null || transcript.isBlank() || activePolicies == null || activePolicies.isEmpty()) {
            return List.of();
        }

        String[] lines = transcript.split("\\R+");
        List<RuleMatch> matches = new ArrayList<>();

        for (PolicyEntity policy : activePolicies) {
            PolicyDtos.PolicyRuleConfig cfg = parseConfig(policy.getRuleConfigurationJson());
            if (cfg == null) continue;

            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.isEmpty()) continue;

                String lower = line.toLowerCase(Locale.ROOT);
                boolean isCustomerLine = lower.startsWith("customer:") || lower.startsWith("user:");
                if (cfg.agentUtteranceOnly() && isCustomerLine) {
                    continue;
                }
                if (isComplianceRefusalOrWarning(policy.getCategory(), lower)) {
                    continue;
                }

                String matchedPattern = findRegexMatch(line, cfg.regexPatterns());
                String matchedKeyword = matchedPattern == null ? findKeywordMatch(lower, cfg.keywords()) : null;

                if (matchedPattern != null || matchedKeyword != null) {
                    double confidence = matchedPattern != null ? 0.98 : 0.91;
                    String reason = matchedPattern != null
                            ? "Deterministic regex policy rule matched (" + policy.getPolicyCode() + " v" + policy.getVersion() + ")"
                            : "Deterministic keyword policy rule matched ('" + matchedKeyword + "')";
                    String evidence = line.length() > 260 ? line.substring(0, 260) : line;
                    String action = cfg.correctiveAction() != null && !cfg.correctiveAction().isBlank()
                            ? cfg.correctiveAction()
                            : "Review against policy " + policy.getPolicyCode();

                    boolean alreadyAddedForPolicyAndEvidence = matches.stream().anyMatch(m ->
                            m.policyCode().equals(policy.getPolicyCode()) && m.evidence().equals(evidence));
                    if (!alreadyAddedForPolicyAndEvidence) {
                        matches.add(new RuleMatch(
                                policy.getPolicyCode(),
                                policy.getVersion(),
                                policy.getCategory(),
                                policy.getSeverity(),
                                confidence,
                                evidence,
                                reason,
                                action,
                                policy.isDeterministicEnforced(),
                                policy.isEscalationRequired()
                        ));
                    }
                }
            }
        }
        return matches;
    }

    private String findRegexMatch(String line, List<String> patterns) {
        if (patterns == null) return null;
        for (String regex : patterns) {
            if (regex == null || regex.isBlank()) continue;
            try {
                if (Pattern.compile(regex).matcher(line).find()) {
                    return regex;
                }
            } catch (Exception ignored) {
                // Ignore invalid regex in admin-authored policy safely
            }
        }
        return null;
    }

    private String findKeywordMatch(String lowerLine, List<String> keywords) {
        if (keywords == null) return null;
        for (String kw : keywords) {
            if (kw != null && !kw.isBlank() && lowerLine.contains(kw.toLowerCase(Locale.ROOT))) {
                return kw;
            }
        }
        return null;
    }

    private boolean isComplianceRefusalOrWarning(ViolationCategory category, String lowerLine) {
        if (category == ViolationCategory.UNAUTHORIZED_GUARANTEE) {
            return lowerLine.contains("cannot guarantee")
                    || lowerLine.contains("can't guarantee")
                    || lowerLine.contains("never guarantee")
                    || lowerLine.contains("do not guarantee");
        }
        if (category == ViolationCategory.PRIVACY_VIOLATION) {
            return lowerLine.contains("never share")
                    || lowerLine.contains("do not share")
                    || lowerLine.contains("don't share")
                    || lowerLine.contains("phishing attempt");
        }
        return false;
    }

    private PolicyDtos.PolicyRuleConfig parseConfig(String json) {
        try {
            return objectMapper.readValue(json, PolicyDtos.PolicyRuleConfig.class);
        } catch (Exception e) {
            return null;
        }
    }

    public record RuleMatch(
            String policyCode,
            int policyVersion,
            ViolationCategory category,
            Severity severity,
            double confidence,
            String evidence,
            String explanation,
            String recommendedAction,
            boolean deterministicEnforced,
            boolean escalationRequired
    ) {
    }
}
