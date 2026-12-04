package com.voxguard.policy;

import com.voxguard.common.Severity;
import com.voxguard.common.ViolationCategory;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "policy_versions", indexes = {
        @Index(name = "idx_pv_code_ver", columnList = "policyCode,version", unique = true)
})
public class PolicyVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 64)
    private String policyCode;

    @Column(nullable = false)
    private int version;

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
    private boolean escalationRequired;

    @Column(nullable = false)
    private boolean deterministicEnforced;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false, length = 64)
    private String updatedBy;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    public UUID getId() { return id; }
    public String getPolicyCode() { return policyCode; }
    public void setPolicyCode(String policyCode) { this.policyCode = policyCode; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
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
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Instant getCreatedAt() { return createdAt; }
}
