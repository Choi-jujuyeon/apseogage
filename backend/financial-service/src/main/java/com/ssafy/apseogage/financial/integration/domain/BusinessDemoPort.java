package com.ssafy.apseogage.financial.integration.domain;
/** Explicit business-scoped synthetic provider selection, configured by the operator. */
public interface BusinessDemoPort {
    boolean matches(long business);
    String version(long business);
    FinancialAccountPort accounts(long business);
    HeldCardPort cards(long business);
}
