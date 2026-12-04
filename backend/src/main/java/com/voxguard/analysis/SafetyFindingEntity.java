package com.voxguard.analysis;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "safety_findings", indexes = {
        @Index(name = "idx_finding_conv", columnList = "conversationId"),
        @Index(name = "idx_finding_dedup", columnList = "dedupKey", unique = true),
        @Index(name = "idx_finding_severity", columnList = "severity"),
        @Index(name = "idx_finding_category", columnList = "category")
})
public class SafetyFindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 128)
    private String conversationId;

    @Column(nullable = false, length = 64)
    private String policyId;

    @Column(nullable = false)
    private int policyVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 48)
    private ViolationCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Severity severity;

    @Column(nullable = false)
    private double confidence;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String evidence;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String explanation;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String recommendedAction;

    @Column(nullable = false, length = 32)
    private String sourceEngine;

    @Column(nullable = false)
    private boolean verifiedInTranscript = true;

    @Column(nullable = false)
    private boolean lowConfidence = false;

    @Column(nullable = false)
    private boolean resolved = false;

    @Column(nullable = false, unique = true, length = 128)
    private String dedupKey;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public String getPolicyId() { return policyId; }
    public void setPolicyId(String policyId) { this.policyId = policyId; }
    public int getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(int policyVersion) { this.policyVersion = policyVersion; }
    public ViolationCategory getCategory() { return category; }
    public void setCategory(ViolationCategory category) { this.category = category; }
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public String getEvidence() { return evidence; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
    public String getRecommendedAction() { return recommendedAction; }
    public void setRecommendedAction(String recommendedAction) { this.recommendedAction = recommendedAction; }
    public String getSourceEngine() { return sourceEngine; }
    public void setSourceEngine(String sourceEngine) { this.sourceEngine = sourceEngine; }
    public boolean isVerifiedInTranscript() { return verifiedInTranscript; }
    public void setVerifiedInTranscript(boolean verifiedInTranscript) { this.verifiedInTranscript = verifiedInTranscript; }
    public boolean isLowConfidence() { return lowConfidence; }
    public void setLowConfidence(boolean lowConfidence) { this.lowConfidence = lowConfidence; }
    public boolean isResolved() { return resolved; }
    public void setResolved(boolean resolved) { this.resolved = resolved; }
    public String getDedupKey() { return dedupKey; }
    public void setDedupKey(String dedupKey) { this.dedupKey = dedupKey; }
    public Instant getCreatedAt() { return createdAt; }
}
