package com.voxguard.invariant;

import java.time.Instant;
import java.util.List;

public final class InvariantDtos {

    private InvariantDtos() {
    }

    public record InvariantCheck(
            String invariantId,
            String name,
            boolean passed,
            String detail
    ) {
    }

    public record InvariantVerificationReport(
            String conversationId,
            boolean allPassed,
            Instant verifiedAt,
            List<InvariantCheck> checks
    ) {
    }

    public record SystemInvariantSummary(
            long totalVerifiedExecutions,
            long passedExecutions,
            long violatedExecutions,
            double complianceRate,
            List<InvariantCheck> platformChecks
    ) {
    }
}
