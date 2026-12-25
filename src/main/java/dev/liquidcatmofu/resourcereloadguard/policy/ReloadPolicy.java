package dev.liquidcatmofu.resourcereloadguard.policy;

public final class ReloadPolicy {
    private ReloadPolicy() {}

    public static ReloadDecision decide(ReloadPolicyMode mode, boolean deferralAvailable) {
        switch (mode) {
            case ALLOW:
                return ReloadDecision.ALLOW;
            case CONFIRM:
                return ReloadDecision.CONFIRM;
            case BLOCK:
                return ReloadDecision.BLOCK;
            case RESTART_ONLY:
                return deferralAvailable ? ReloadDecision.DEFER : ReloadDecision.BLOCK;
            default:
                return ReloadDecision.CONFIRM;
        }
    }
}
