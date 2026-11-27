package com.taiade.ruleengine.domain.scoring;

import com.taiade.ruleengine.domain.model.CaseData;

import java.util.Optional;

/**
 * Port to the statistical approval model. The domain depends only on this interface; the HTTP
 * client lives in {@code com.taiade.ruleengine.scoring}.
 *
 * <p>Implementations must never throw: an unavailable model returns {@link Optional#empty()}, and
 * the rule set routes such applications to human review.
 */
public interface ApprovalModel {

    Optional<ModelScore> score(CaseData application);

    record ModelScore(String modelVersion, double approvalProbability) {
        public ModelScore {
            if (approvalProbability < 0 || approvalProbability > 1) {
                throw new IllegalArgumentException("approvalProbability must be in [0, 1]");
            }
        }
    }

    /** Used when the ML service is disabled: every application goes to review. */
    ApprovalModel UNAVAILABLE = application -> Optional.empty();
}
