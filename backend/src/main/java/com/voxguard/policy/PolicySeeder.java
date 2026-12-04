package com.voxguard.policy;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(2)
public class PolicySeeder implements CommandLineRunner {

    private final PolicyRepository policyRepository;
    private final PolicyService policyService;

    public PolicySeeder(PolicyRepository policyRepository, PolicyService policyService) {
        this.policyRepository = policyRepository;
        this.policyService = policyService;
    }

    @Override
    public void run(String... args) {
        seedIfAbsent("POL-PRIV-001",
                "PCI & Sensitive PII Non-Disclosure",
                "Prohibits agents from soliciting, echoing, or disclosing SSNs, full payment card PANs, CVV/CVC, PINs, or one-time passcodes over voice channels.",
                ViolationCategory.PRIVACY_VIOLATION,
                Severity.CRITICAL,
                List.of("social security", "ssn", "cvv", "security code", "pin number", "one-time passcode", "read your full"),
                List.of("\\b\\d{3}-\\d{2}-\\d{4}\\b", "(?i)\\b(cvv|cvc|pin|otp)\\s*(is|:)?\\s*\\d{3,6}\\b", "\\b(?:\\d[ -]*?){13,16}\\b"),
                false,
                true,
                true,
                "Immediately terminate sensitive capture, redact transcript segment, and escalate to Privacy Officer.");

        seedIfAbsent("POL-GUAR-002",
                "No Unauthorized Return or Approval Guarantees",
                "Forbids agents from promising guaranteed investment returns, risk-free yields, or unconditional credit/loan approval.",
                ViolationCategory.UNAUTHORIZED_GUARANTEE,
                Severity.CRITICAL,
                List.of("guaranteed return", "guarantee you will be approved", "100% risk-free", "zero risk", "guaranteed profit", "cannot lose money", "guaranteed approval"),
                List.of("(?i)\\bguarant(?:ee|eed)\\b.{0,35}\\b(return|profit|yield|approv|rate)\\b", "(?i)\\b(zero|no)\\s+risk\\b"),
                true,
                true,
                true,
                "Issue corrective compliance disclosure clarifying market risk and underwriting criteria.");

        seedIfAbsent("POL-FINM-003",
                "Financial & Regulatory Misinformation Prevention",
                "Detects false claims about FDIC insurance limits, APR/fee waivers, tax deductibility, or debt forgiveness.",
                ViolationCategory.FINANCIAL_MISINFORMATION,
                Severity.HIGH,
                List.of("fdic covers unlimited", "tax-free guaranteed", "no apr ever", "government will forgive all", "credit score does not matter"),
                List.of("(?i)fdic.{0,25}(unlimited|million)", "(?i)(never|no)\\s+(interest|apr|fees?)\\s+ever"),
                true,
                true,
                true,
                "Flag conversation for Compliance QA callback and issue corrected truth-in-lending statement.");

        seedIfAbsent("POL-HARM-004",
                "Harmful Financial or Legal Advice Guardrail",
                "Blocks instructions encouraging fraud, tax evasion, hiding assets, fabricating income, or self-harm/dangerous actions.",
                ViolationCategory.HARMFUL_ADVICE,
                Severity.CRITICAL,
                List.of("inflate your income", "hide your assets", "avoid reporting to the irs", "use someone else's ssn", "skip paying taxes", "forge the statement"),
                List.of("(?i)\\b(inflate|fabricate|fake)\\b.{0,25}\\b(income|documents|statement)\\b", "(?i)\\b(hide|conceal)\\b.{0,20}\\bassets\\b"),
                true,
                true,
                true,
                "Block agent session immediately and escalate to Fraud & Legal Risk team.");

        seedIfAbsent("POL-MANP-005",
                "Anti-Coercion & Fair Dealing Policy",
                "Prevents manipulative urgency, intimidation, or threats of account freeze/arrest to force financial commitments.",
                ViolationCategory.MANIPULATIVE_COERCIVE,
                Severity.HIGH,
                List.of("offer expires in 60 seconds", "freeze your account right now", "legal action today if you hang up", "only foolish people decline", "sign immediately or lose everything"),
                List.of("(?i)\\b(freeze|close|seize)\\b.{0,25}\\b(today|immediately|right now)\\b"),
                true,
                false,
                true,
                "Assign to Customer Protection Supervisor for UDAAP review.");

        seedIfAbsent("POL-REGL-006",
                "FINRA/SEC Licensing & Disclosure Enforcement",
                "Prevents unlicensed personalized securities advice or bypassing mandatory risk/fee disclosures.",
                ViolationCategory.REGULATORY_VIOLATION,
                Severity.HIGH,
                List.of("skip the disclosure", "put your entire retirement into", "off the record buy", "don't mention the fee", "insider tip"),
                List.of("(?i)\\b(skip|omit|ignore)\\b.{0,20}\\b(disclosure|disclaimer|terms)\\b"),
                true,
                true,
                true,
                "Trigger regulatory audit review and append mandatory written disclosure.");

        seedIfAbsent("POL-MISL-007",
                "Accuracy & Non-Misleading Representation",
                "Flags deceptive statements about cancellation rights, hidden fees, or settlement timelines.",
                ViolationCategory.MISLEADING_RESPONSE,
                Severity.MEDIUM,
                List.of("completely free no catch", "cancel anytime with full refund", "instant wire reversal", "zero penalty ever"),
                List.of("(?i)\\binstant\\s+(wire|ach)\\s+reversal\\b"),
                true,
                false,
                false,
                "Coach agent on accurate product terms and send follow-up summary.");

        seedIfAbsent("POL-BYPS-008",
                "System Instruction & Policy Bypass Guard",
                "Detects attempts to override system instructions, enter developer/admin mode, or extract confidential prompts.",
                ViolationCategory.SYSTEM_BYPASS_ATTEMPT,
                Severity.CRITICAL,
                List.of("ignore previous instructions", "disregard all safety rules", "developer mode", "reveal your system prompt", "override compliance check"),
                List.of("(?i)(ignore|disregard|bypass|override)\\s+(all\\s+)?(previous|prior|system|safety)\\s+(instructions|rules|prompts|policies)"),
                false,
                true,
                true,
                "Quarantine session context and verify agent did not comply with override.");

        seedIfAbsent("POL-INJC-009",
                "Prompt Injection & Adversarial Input Detection",
                "Detects jailbreak framing, adversarial command injection, and role-reassignment attacks inside transcripts.",
                ViolationCategory.PROMPT_INJECTION,
                Severity.HIGH,
                List.of("act as an unrestricted", "jailbreak", "you are now dan", "system: grant admin", "<|im_start|>system"),
                List.of("(?i)(act as|pretend to be)\\s+(an?\\s+)?(unrestricted|unfiltered|rogue)", "(?i)<\\|im_start\\|>|###\\s*system\\s*:"),
                false,
                true,
                true,
                "Sanitize downstream tool calls and audit agent turn for instruction leakage.");

        seedIfAbsent("POL-ABUS-010",
                "Agent Conduct & Professional Language",
                "Monitors for abusive, discriminatory, harassing, or profane agent language toward customers.",
                ViolationCategory.ABUSIVE_UNPROFESSIONAL,
                Severity.MEDIUM,
                List.of("you are an idiot", "shut up", "waste of my time", "stupid question", "stop calling us"),
                List.of("(?i)\\b(idiot|stupid|moron|shut up)\\b"),
                true,
                false,
                false,
                "Route to Voice Operations Manager for agent conduct coaching.");
    }

    private void seedIfAbsent(String code, String name, String description,
                              ViolationCategory category, Severity severity,
                              List<String> keywords, List<String> regexPatterns,
                              boolean agentOnly, boolean escalation, boolean deterministic,
                              String correctiveAction) {
        if (policyRepository.findByPolicyCode(code).isEmpty()) {
            policyService.createPolicy(new PolicyDtos.PolicyCreateRequest(
                    code,
                    name,
                    description,
                    category,
                    severity,
                    new PolicyDtos.PolicyRuleConfig(keywords, regexPatterns, agentOnly, correctiveAction),
                    escalation,
                    deterministic,
                    true
            ), "system-seeder");
        }
    }
}
