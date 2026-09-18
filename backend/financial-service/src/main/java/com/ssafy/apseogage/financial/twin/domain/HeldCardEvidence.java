package com.ssafy.apseogage.financial.twin.domain;

import java.time.LocalDate;

/** Safe immutable reference projection. Keys are opaque revision references, never database IDs. */
public record HeldCardEvidence(String evidenceKey,String sourceId,String kind,long amount,LocalDate date,
        String status,boolean billed,String paymentStatus) {
    public boolean unpaid() { return !"CANCELLED".equals(status) && "UNPAID".equals(paymentStatus); }
    public boolean usable() { return unpaid() && ("BILL".equals(kind) || "TRANSACTION".equals(kind) && "APPROVED".equals(status) && !billed); }
}
