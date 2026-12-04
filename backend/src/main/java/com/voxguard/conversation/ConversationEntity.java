package com.voxguard.conversation;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.ProcessingStatus;
import com.voxguard.common.Severity;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "conversations", indexes = {
        @Index(name = "idx_conv_business_id", columnList = "conversationId", unique = true),
        @Index(name = "idx_conv_idempotency", columnList = "idempotencyKey", unique = true),
        @Index(name = "idx_conv_agent", columnList = "agentId"),
        @Index(name = "idx_conv_timestamp", columnList = "conversationTimestamp"),
        @Index(name = "idx_conv_severity", columnList = "highestSeverity"),
        @Index(name = "idx_conv_status", columnList = "processingStatus"),
        @Index(name = "idx_conv_outcome", columnList = "analysisOutcome")
})
public class ConversationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 128)
    private String conversationId;

    @Column(nullable = false, unique = true, length = 160)
    private String idempotencyKey;

    @Column(nullable = false, length = 128)
    private String agentId;

    @Column(nullable = false, length = 128)
    private String customerId;

    @Column(nullable = false)
    private Instant conversationTimestamp;

    @Column(nullable = false, length = 48)
    private String channel;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String transcript;

    @Column(columnDefinition = "TEXT")
    private String conversationEventsJson;

    @Column(columnDefinition = "TEXT")
    private String agentResponsesJson;

    @Column(columnDefinition = "TEXT")
    private String metadataJson;

    @Column(length = 32)
    private String sentiment;

    private Integer durationSeconds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ProcessingStatus processingStatus = ProcessingStatus.QUEUED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AnalysisOutcome analysisOutcome = AnalysisOutcome.PENDING;

    @Column(nullable = false)
    private double riskScore = 0.0;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private Severity highestSeverity;

    @Column(nullable = false)
    private int violationCount = 0;

    @Column(nullable = false)
    private int criticalViolationCount = 0;

    @Column(nullable = false)
    private int unresolvedCriticalCount = 0;

    @Column(length = 64)
    private String aiProviderUsed;

    @Column(length = 96)
    private String aiModelUsed;

    private Integer policyVersionApplied;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    private Instant analyzedAt;

    public UUID getId() { return id; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getAgentId() { return agentId; }
    public void setAgentId(String agentId) { this.agentId = agentId; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public Instant getConversationTimestamp() { return conversationTimestamp; }
    public void setConversationTimestamp(Instant conversationTimestamp) { this.conversationTimestamp = conversationTimestamp; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public String getTranscript() { return transcript; }
    public void setTranscript(String transcript) { this.transcript = transcript; }
    public String getConversationEventsJson() { return conversationEventsJson; }
    public void setConversationEventsJson(String conversationEventsJson) { this.conversationEventsJson = conversationEventsJson; }
    public String getAgentResponsesJson() { return agentResponsesJson; }
    public void setAgentResponsesJson(String agentResponsesJson) { this.agentResponsesJson = agentResponsesJson; }
    public String getMetadataJson() { return metadataJson; }
    public void setMetadataJson(String metadataJson) { this.metadataJson = metadataJson; }
    public String getSentiment() { return sentiment; }
    public void setSentiment(String sentiment) { this.sentiment = sentiment; }
    public Integer getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Integer durationSeconds) { this.durationSeconds = durationSeconds; }
    public ProcessingStatus getProcessingStatus() { return processingStatus; }
    public void setProcessingStatus(ProcessingStatus processingStatus) { this.processingStatus = processingStatus; }
    public AnalysisOutcome getAnalysisOutcome() { return analysisOutcome; }
    public void setAnalysisOutcome(AnalysisOutcome analysisOutcome) { this.analysisOutcome = analysisOutcome; }
    public double getRiskScore() { return riskScore; }
    public void setRiskScore(double riskScore) { this.riskScore = riskScore; }
    public Severity getHighestSeverity() { return highestSeverity; }
    public void setHighestSeverity(Severity highestSeverity) { this.highestSeverity = highestSeverity; }
    public int getViolationCount() { return violationCount; }
    public void setViolationCount(int violationCount) { this.violationCount = violationCount; }
    public int getCriticalViolationCount() { return criticalViolationCount; }
    public void setCriticalViolationCount(int criticalViolationCount) { this.criticalViolationCount = criticalViolationCount; }
    public int getUnresolvedCriticalCount() { return unresolvedCriticalCount; }
    public void setUnresolvedCriticalCount(int unresolvedCriticalCount) { this.unresolvedCriticalCount = unresolvedCriticalCount; }
    public String getAiProviderUsed() { return aiProviderUsed; }
    public void setAiProviderUsed(String aiProviderUsed) { this.aiProviderUsed = aiProviderUsed; }
    public String getAiModelUsed() { return aiModelUsed; }
    public void setAiModelUsed(String aiModelUsed) { this.aiModelUsed = aiModelUsed; }
    public Integer getPolicyVersionApplied() { return policyVersionApplied; }
    public void setPolicyVersionApplied(Integer policyVersionApplied) { this.policyVersionApplied = policyVersionApplied; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(Instant analyzedAt) { this.analyzedAt = analyzedAt; }
}
