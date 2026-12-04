package com.voxguard.policy;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "policies", indexes = {
        @Index(name = "idx_policy_code", columnList = "policyCode", unique = true),
        @Index(name = "idx_policy_enabled", columnList = "enabled")
})
public class PolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String policyCode;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 48)
    private ViolationCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Severity severity;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String ruleConfigurationJson;

    @Column(nullable = false)
    private boolean escalationRequired = false;

    @Column(nullable = false)
    private boolean deterministicEnforced = true;

    @Column(nullable = false)
    private int version = 1;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false)
    private long matchCount = 0L;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public UUID getId() { return id; }
    public String getPolicyCode() { return policyCode; }
    public void setPolicyCode(String policyCode) { this.policyCode = policyCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ViolationCategory getCategory() { return category; }
    public void setCategory(ViolationCategory category) { this.category = category; }
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    public String getRuleConfigurationJson() { return ruleConfigurationJson; }
    public void setRuleConfigurationJson(String ruleConfigurationJson) { this.ruleConfigurationJson = ruleConfigurationJson; }
    public boolean isEscalationRequired() { return escalationRequired; }
    public void setEscalationRequired(boolean escalationRequired) { this.escalationRequired = escalationRequired; }
    public boolean isDeterministicEnforced() { return deterministicEnforced; }
    public void setDeterministicEnforced(boolean deterministicEnforced) { this.deterministicEnforced = deterministicEnforced; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public long getMatchCount() { return matchCount; }
    public void setMatchCount(long matchCount) { this.matchCount = matchCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
