package com.ssafy.apseogage.financial.heldcard.presentation;

import java.time.*;
import java.util.List;

/** Allowlisted public evidence; provider card tokens never appear here. */
public final class HeldCardResponses {
    private HeldCardResponses() {}
    public record Candidate(String selectionToken, Instant expiresAt, String issuerName,
        String cardName, String numberMasked, int withdrawalWeekday,
        String connectedSourceId, String connectionStatus) {}
    public record Candidates(List<Candidate> cards, String provenance) {
        public Candidates(List<Candidate> cards) { this(List.copyOf(cards), "EDUCATIONAL_PROVIDER"); }
    }
    public record ConnectRequest(String selectionToken) {
        @Override public String toString() { return "ConnectRequest[selectionToken=****]"; }
    }
    public record Connection(String dataSourceId, String type, String nextAction) {
        public Connection(String id) { this(id,"HELD_CARD","INITIAL_SYNC"); }
    }
    public record Transaction(String transactionId, LocalDate date, LocalTime time,
        String merchantName, String categoryName, long amount, String status, boolean billed,
        String paymentStatus) {}
    public record Bill(String month, int week, LocalDate billingDate, long totalAmount,
        String status, LocalDate paymentDate, LocalTime paymentTime) {}
    public record Page<T>(String dataSourceId, List<T> items, int page, int size, long totalElements,
        String provenance, String coverageStatus, boolean analysisApplied) {
        public Page(String id,List<T> items,int page,int size,long total) {
            this(id,List.copyOf(items),page,size,total,"EDUCATIONAL_PROVIDER","UNKNOWN",false);
        }
    }
}
