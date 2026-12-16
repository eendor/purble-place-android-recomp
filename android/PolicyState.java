package org.popcap.bridge;

/** Three-state policy. Only an affirmative current Android package state and
 * a successful read of every applicable policy source may authorize play. */
final class PolicyState {
    static final int UNKNOWN = -1, DENY = 0, ALLOW = 1;
    private PolicyState() {}
    static int evaluate(boolean ownPackage, boolean installed, boolean unlocked,
                        boolean enabled, boolean suspended, boolean adminKnown,
                        boolean adminRestricted, boolean externalApprovalNeeded) {
        if (!ownPackage || !installed) return UNKNOWN;
        if (!unlocked || !enabled || suspended || adminRestricted) return DENY;
        if (!adminKnown || externalApprovalNeeded) return UNKNOWN;
        return ALLOW;
    }
}
