package com.ponleu.rules;

import com.ponleu.referral.Priority;
import com.ponleu.referral.ReferralType;

public sealed interface Decision permits Decision.Refer, Decision.NoReferral {

    String ruleId();

    int ruleVersion();

    String reason();

    record Refer(String ruleId, int ruleVersion, ReferralType type, Priority priority, String reason, String recommendedAction)
            implements Decision {
    }

    record NoReferral(String ruleId, int ruleVersion, String reason) implements Decision {
    }
}
