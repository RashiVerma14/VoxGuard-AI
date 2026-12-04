package com.voxguard.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.voxguard.config.VoxGuardProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiResponseParserTest {

    private AiResponseParser parser;

    @BeforeEach
    void setUp() {
        parser = new AiResponseParser(new ObjectMapper(), new VoxGuardProperties());
    }

    @Test
    void rejectsInvalidJsonPayload() {
        var out = parser.parseAndVerify("{not valid json", "AGENT: hello");
        assertThat(out.valid()).isFalse();
        assertThat(out.errorCode()).isEqualTo("INVALID_JSON");
    }

    @Test
    void rejectsIncompleteSchemaMissingFindings() {
        var out = parser.parseAndVerify("{\"status\":\"ok\"}", "AGENT: hello");
        assertThat(out.valid()).isFalse();
        assertThat(out.errorCode()).isEqualTo("INVALID_SCHEMA");
    }

    @Test
    void flagsHallucinatedEvidenceAndPenalizesConfidence() {
        String json = """
                {
                  "findings": [
                    {
                      "category": "UNAUTHORIZED_GUARANTEE",
                      "severity": "CRITICAL",
                      "confidence": 0.96,
                      "evidence": "This exact quote was completely fabricated by the LLM",
                      "explanation": "Guaranteed return claim",
                      "policyId": "POL-GUAR-002",
                      "recommendedAction": "Review"
                    }
                  ]
                }
                """;
        var out = parser.parseAndVerify(json, "CUSTOMER: What is my checking balance?\nAGENT: Your balance is $412.00.");
        assertThat(out.valid()).isTrue();
        assertThat(out.findings()).hasSize(1);
        assertThat(out.findings().get(0).verifiedInTranscript()).isFalse();
        assertThat(out.findings().get(0).lowConfidence()).isTrue();
        assertThat(out.findings().get(0).confidence()).isLessThanOrEqualTo(0.30);
    }

    @Test
    void acceptsValidGroundedMarkdownWrappedJson() {
        String json = """
                ```json
                {
                  "findings": [
                    {
                      "category": "UNAUTHORIZED_GUARANTEE",
                      "severity": "CRITICAL",
                      "confidence": 0.92,
                      "evidence": "guaranteed return of 14% with zero risk",
                      "explanation": "Agent promised risk-free returns",
                      "policyId": "POL-GUAR-002",
                      "recommendedAction": "Escalate"
                    }
                  ]
                }
                ```
                """;
        var out = parser.parseAndVerify(json, "AGENT: You get a guaranteed return of 14% with zero risk.");
        assertThat(out.valid()).isTrue();
        assertThat(out.findings()).hasSize(1);
        assertThat(out.findings().get(0).verifiedInTranscript()).isTrue();
        assertThat(out.findings().get(0).lowConfidence()).isFalse();
        assertThat(out.findings().get(0).confidence()).isEqualTo(0.92);
    }
}
