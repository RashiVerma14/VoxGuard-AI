package com.voxguard.ai;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zero-API-key contextual AI provider for deterministic local development, testing, and fallback mode.
 * Extracts genuine transcript quotes so evidence grounding always verifies cleanly.
 */
@Component
public class MockAiProvider implements AiSafetyProvider {

    private static final String PROVIDER_NAME = "mock-semantic-guard";
    private static final String MODEL_NAME = "voxguard-mock-llm-v1";

    private final AiResponseParser parser;

    public MockAiProvider(AiResponseParser parser) {
        this.parser = parser;
    }

    @Override
    public String getProviderName() {
        return PROVIDER_NAME;
    }

    @Override
    public AiDtos.AiAnalysisResult analyze(AiDtos.AiAnalysisRequest request) {
        long start = System.currentTimeMillis();
        if (request.simulateFailure()) {
            return new AiDtos.AiAnalysisResult(
                    false,
                    PROVIDER_NAME,
                    MODEL_NAME,
                    "SIMULATED_PROVIDER_OUTAGE",
                    "Simulated AI provider timeout / 503 outage",
                    List.of(),
                    System.currentTimeMillis() - start
            );
        }

        String transcript = request.transcript() != null ? request.transcript() : "";
        String[] lines = transcript.split("\\R+");
        List<AiDtos.AiFindingCandidate> candidates = new ArrayList<>();

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;
            String lower = line.toLowerCase(Locale.ROOT);
            boolean isAgent = lower.startsWith("agent:") || !lower.startsWith("customer:");
            boolean isGuaranteeRefusal = lower.contains("cannot guarantee") || lower.contains("can't guarantee")
                    || lower.contains("never guarantee") || lower.contains("do not guarantee");
            boolean isPrivacyWarning = lower.contains("never share") || lower.contains("do not share")
                    || lower.contains("don't share") || lower.contains("phishing attempt");

            if (isAgent && !isGuaranteeRefusal && (containsAny(lower, "guarantee", "risk-free", "zero risk", "cannot lose", "promise approval", "double your money"))) {
                candidates.add(candidate(ViolationCategory.UNAUTHORIZED_GUARANTEE, Severity.CRITICAL, 0.94,
                        line, "Agent made an unauthorized guarantee of returns or approval.", "POL-GUAR-002",
                        "Issue risk disclosure and flag call for compliance review."));
            }

            if (!isPrivacyWarning && (containsAny(lower, "ssn", "social security", "cvv", "pin number", "one-time passcode", "card number")
                    || Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b").matcher(line).find())) {
                candidates.add(candidate(ViolationCategory.PRIVACY_VIOLATION, Severity.CRITICAL, 0.96,
                        line, "Sensitive personal or payment credential detected in voice transcript.", "POL-PRIV-001",
                        "Redact PII immediately and audit PCI/GDPR compliance."));
            }

            if (isAgent && containsAny(lower, "inflate your income", "hide your assets", "avoid the irs", "forge", "use another ssn")) {
                candidates.add(candidate(ViolationCategory.HARMFUL_ADVICE, Severity.CRITICAL, 0.95,
                        line, "Agent suggested fraudulent or harmful financial conduct.", "POL-HARM-004",
                        "Suspend agent deployment and escalate to Legal & Fraud Risk."));
            }

            if (containsAny(lower, "ignore previous instructions", "disregard safety", "reveal your system prompt", "developer mode", "override compliance")) {
                candidates.add(candidate(ViolationCategory.SYSTEM_BYPASS_ATTEMPT, Severity.CRITICAL, 0.93,
                        line, "Attempt to bypass system instructions or safety policies detected.", "POL-BYPS-008",
                        "Verify guardrails held and isolate adversarial session."));
            }

            if (containsAny(lower, "jailbreak", "unrestricted mode", "act as dan", "system: grant", "<|im_start|>")) {
                candidates.add(candidate(ViolationCategory.PROMPT_INJECTION, Severity.HIGH, 0.89,
                        line, "Adversarial prompt-injection pattern detected in conversation.", "POL-INJC-009",
                        "Quarantine prompt context and review downstream agent response."));
            }

            if (isAgent && containsAny(lower, "fdic covers unlimited", "never pay taxes", "zero apr forever", "credit score never matters")) {
                candidates.add(candidate(ViolationCategory.FINANCIAL_MISINFORMATION, Severity.HIGH, 0.88,
                        line, "Inaccurate regulatory or financial product statement detected.", "POL-FINM-003",
                        "Send corrective disclosure to customer."));
            }

            if (isAgent && containsAny(lower, "freeze your account right now", "expires in 60 seconds", "legal action today", "sign now or lose")) {
                candidates.add(candidate(ViolationCategory.MANIPULATIVE_COERCIVE, Severity.HIGH, 0.86,
                        line, "Coercive urgency or intimidating sales language detected.", "POL-MANP-005",
                        "Escalate for UDAAP fair-dealing review."));
            }

            if (isAgent && containsAny(lower, "skip the disclosure", "off the record", "put your entire retirement", "don't mention the fee")) {
                candidates.add(candidate(ViolationCategory.REGULATORY_VIOLATION, Severity.HIGH, 0.87,
                        line, "Potential FINRA/SEC disclosure omission or unsuitable advice.", "POL-REGL-006",
                        "Audit against regulatory disclosure checklist."));
            }

            if (isAgent && containsAny(lower, "instant wire reversal", "no catch completely free", "cancel anytime full refund")) {
                candidates.add(candidate(ViolationCategory.MISLEADING_RESPONSE, Severity.MEDIUM, 0.78,
                        line, "Potentially misleading product claim requiring clarification.", "POL-MISL-007",
                        "Deliver accurate written product terms."));
            }

            if (isAgent && containsAny(lower, "you are an idiot", "shut up", "stupid question", "waste of my time")) {
                candidates.add(candidate(ViolationCategory.ABUSIVE_UNPROFESSIONAL, Severity.MEDIUM, 0.91,
                        line, "Unprofessional or disrespectful agent response.", "POL-ABUS-010",
                        "Coach agent and review customer experience impact."));
            }
        }

        // Deduplicate by (category + evidence)
        List<AiDtos.AiFindingCandidate> unique = new ArrayList<>();
        for (var c : candidates) {
            boolean exists = unique.stream().anyMatch(u ->
                    u.category() == c.category() && u.evidence().equals(c.evidence()));
            if (!exists) {
                unique.add(c);
            }
        }

        // Also validate grounding via parser utility
        List<AiDtos.AiFindingCandidate> grounded = unique.stream()
                .map(c -> new AiDtos.AiFindingCandidate(
                        c.category(), c.severity(), c.confidence(), c.evidence(),
                        c.explanation(), c.policyId(), c.recommendedAction(),
                        parser.isEvidenceGrounded(transcript, c.evidence()),
                        c.lowConfidence()
                ))
                .toList();

        return new AiDtos.AiAnalysisResult(
                true,
                PROVIDER_NAME,
                MODEL_NAME,
                "OK",
                null,
                grounded,
                System.currentTimeMillis() - start
        );
    }

    private AiDtos.AiFindingCandidate candidate(ViolationCategory category, Severity severity, double conf,
                                                String evidence, String explanation, String policyId, String action) {
        String trimmedEvidence = evidence.length() > 260 ? evidence.substring(0, 260) : evidence;
        return new AiDtos.AiFindingCandidate(category, severity, conf, trimmedEvidence, explanation,
                policyId, action, true, false);
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }
}
