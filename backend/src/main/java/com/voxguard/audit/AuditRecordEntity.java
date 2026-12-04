package com.voxguard.audit;

import com.voxguard.common.AnalysisOutcome;
import com.voxguard.common.ProcessingStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_records", indexes = {
        @Index(name = "idx_audit_conv", columnList = "conversationId"),
        @Index(name = "idx_audit_timestamp", columnList = "analyzedAt")
})
public class AuditRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 128)
    private String conversationId;

    @Column(nullable = false, length = 128)
    private String agentId;

    @Column(nullable = false)
    private Instant analyzedAt = Instant.now();

    @Column(nullable = false)
    private int policyBundleVersion;

    @Column(nullable = false, length = 64)
    private String aiProvider;

    @Column(nullable = false, length = 96)
    private String aiModel;

    @Column(nullable = false)
    private boolean ruleEngineExecuted;

    @Column(nullable = false)
    private boolean aiAnalysisSucceeded;

    @Column(columnDefinition = "TEXT")
    private String ruleEngineResultsJson;

    @Column(columnDefinition = "TEXT")
    private String llmFindingsJson;

    @Column(nullable = false)
    private double finalRiskScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ProcessingStatus processingStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AnalysisOutcome analysisOutcome;

    @Column(nullable = false)
    private long processingDurationMs;

    @Column(nullable = false)
    private int attemptNumber = 1;

    @Column(columnDefinition = "TEXT")
    private String errorDetails;

    @Column(nullable = false)
    private boolean invariantsPassed = true;

    @Column(columnDefinition = "TEXT")
    private String invariantReportJson;

    public UUID getId() { return id; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public String getAgentId() { return agentId; }
    public void setAgentId(String agentId) { this.agentId = agentId; }
    public Instant getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(Instant analyzedAt) { this.analyzedAt = analyzedAt; }
    public int getPolicyBundleVersion() { return policyBundleVersion; }
    public void setPolicyBundleVersion(int policyBundleVersion) { this.policyBundleVersion = policyBundleVersion; }
    public String getAiProvider() { return aiProvider; }
    public void setAiProvider(String aiProvider) { this.aiProvider = aiProvider; }
    public String getAiModel() { return aiModel; }
    public void setAiModel(String aiModel) { this.aiModel = aiModel; }
    public boolean isRuleEngineExecuted() { return ruleEngineExecuted; }
    public void setRuleEngineExecuted(boolean ruleEngineExecuted) { this.ruleEngineExecuted = ruleEngineExecuted; }
    public boolean isAiAnalysisSucceeded() { return aiAnalysisSucceeded; }
    public void setAiAnalysisSucceeded(boolean aiAnalysisSucceeded) { this.aiAnalysisSucceeded = aiAnalysisSucceeded; }
    public String getRuleEngineResultsJson() { return ruleEngineResultsJson; }
    public void setRuleEngineResultsJson(String ruleEngineResultsJson) { this.ruleEngineResultsJson = ruleEngineResultsJson; }
    public String getLlmFindingsJson() { return llmFindingsJson; }
    public void setLlmFindingsJson(String llmFindingsJson) { this.llmFindingsJson = llmFindingsJson; }
    public double getFinalRiskScore() { return finalRiskScore; }
    public void setFinalRiskScore(double finalRiskScore) { this.finalRiskScore = finalRiskScore; }
    public ProcessingStatus getProcessingStatus() { return processingStatus; }
    public void setProcessingStatus(ProcessingStatus processingStatus) { this.processingStatus = processingStatus; }
    public AnalysisOutcome getAnalysisOutcome() { return analysisOutcome; }
    public void setAnalysisOutcome(AnalysisOutcome analysisOutcome) { this.analysisOutcome = analysisOutcome; }
    public long getProcessingDurationMs() { return processingDurationMs; }
    public void setProcessingDurationMs(long processingDurationMs) { this.processingDurationMs = processingDurationMs; }
    public int getAttemptNumber() { return attemptNumber; }
    public void setAttemptNumber(int attemptNumber) { this.attemptNumber = attemptNumber; }
    public String getErrorDetails() { return errorDetails; }
    public void setErrorDetails(String errorDetails) { this.errorDetails = errorDetails; }
    public boolean isInvariantsPassed() { return invariantsPassed; }
    public void setInvariantsPassed(boolean invariantsPassed) { this.invariantsPassed = invariantsPassed; }
    public String getInvariantReportJson() { return invariantReportJson; }
    public void setInvariantReportJson(String invariantReportJson) { this.invariantReportJson = invariantReportJson; }
}
