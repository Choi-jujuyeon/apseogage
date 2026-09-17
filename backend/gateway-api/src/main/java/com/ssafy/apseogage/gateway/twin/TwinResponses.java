package com.ssafy.apseogage.gateway.twin;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

/** Explicit public boundary; no private transport field or source primary key is serialized. */
public final class TwinResponses {
    private TwinResponses() {}
    @Schema(types={"null"},name="TwinNull") public static final class NullValue { private NullValue(){} }
    public record Intake(String reason, LocalDate baseDate) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @Schema(name="TwinAcceptanceResponse")
    public record Acceptance(String jobId,String type,String status,String retryOfJobId) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record JobEnvelope(Long storeId, JobSource job) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record AcceptanceEnvelope(Long storeId, Acceptance job) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record JobSource(String jobId,String type,String status,String stage,Integer progressPercent,
        Boolean retryable,String errorCode,String errorMessage,VersionRef resultRef,String retryOfJobId,String requestId,
        OffsetDateTime createdAt,OffsetDateTime startedAt,OffsetDateTime completedAt,OffsetDateTime updatedAt) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record VersionRef(Long twinVersion) {}
    @Schema(name="TwinJobError",requiredProperties={"code","message"})
    public record JobError(String code,String message) {}
    @Schema(name="TwinResultRef",requiredProperties={"type","twinVersion"})
    public record ResultRef(String type,Long twinVersion) {}
    @JsonInclude(JsonInclude.Include.ALWAYS)
    @Schema(name="TwinJobResponse") public record Job(String jobId,String requestId,String type,String status,Integer progress,
        String phase,String unit,Long processedCount,Long totalCount,OffsetDateTime updatedAt,boolean retryable,
        @Schema(implementation=Object.class,anyOf={JobError.class,NullValue.class}) JobError error,
        @Schema(implementation=Object.class,anyOf={ResultRef.class,NullValue.class}) ResultRef resultRef,
        OffsetDateTime startedAt,OffsetDateTime finishedAt,boolean staleTwin) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    public record DataRange(LocalDate from,LocalDate to,Long months) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record Confidence(String level,String reason,List<String> insufficientAreas) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record Frequency(String type,Integer dayOfMonth,Integer intervalValue) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Recurring(String patternId,String label,String category,@Schema(nullable=true,types={"integer","null"}) Long amount,
        @Schema(nullable=true,types={"integer","null"}) Long averageAmount,Frequency frequency,LocalDate effectiveFrom,LocalDate effectiveTo,String source) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Scheduled(String scheduledCashflowId,String direction,String category,
        @Schema(nullable=true,types={"integer","null"}) Long amount,OffsetDateTime expectedAt,String source,String reconciliationStatus) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Versions(String classificationVersion,String patternVersion,String forecastVersion,String schemaVersion) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    public record ActualMonth(String month,@Schema(nullable=true,types={"integer","null"}) Long cashIn,
        @Schema(nullable=true,types={"integer","null"}) Long cashOut,
        @Schema(nullable=true,types={"integer","null"}) Long netCashFlow,String dataStatus) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record DiagnosticAvailability(String actualCashFlow,String currentCashBalance,
        String remainingFixedCost,String taxReserve,String availableCash) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    @Schema(name="TwinDiagnostic") public record Diagnostic(OffsetDateTime analysisStart,OffsetDateTime analysisEnd,Long transactionCount,
        Long recurringPatternCount,Long unclassifiedCount,@Schema(nullable=true,types={"integer","null"}) Long actualCashIn,
        @Schema(nullable=true,types={"integer","null"}) Long actualCashOut,
        @Schema(nullable=true,types={"integer","null"}) Long actualNetCashFlow,
        @Schema(nullable=true,types={"integer","null"}) Long monthlyAverageCashIn,
        @Schema(nullable=true,types={"integer","null"}) Long monthlyAverageCashOut,Integer eligibleMonthCount,
        @Schema(nullable=true,types={"integer","null"}) Long currentCashBalance,
        String cashBalanceCoverage,@Schema(nullable=true,types={"integer","null"}) Long remainingFixedCost,
        @Schema(nullable=true,types={"integer","null"}) Long taxReserve,
        @Schema(nullable=true,types={"integer","null"}) Long availableCash,
        List<ActualMonth> analyzedMonths,List<ActualMonth> completedComparisonMonths,DiagnosticAvailability availability) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    @Schema(name="TwinViewResponse") public record Twin(String businessId,String storeId,Long twinVersion,OffsetDateTime asOf,
        LocalDate baseDate,String availability,Boolean simulationReady,List<String> limitations,OffsetDateTime createdAt,
        @Schema(nullable=true,types={"integer","null"}) Long currentCash,DataRange dataRange,Confidence confidence,List<Recurring> recurringOutflows,
        List<Recurring> recurringInflows,List<Scheduled> scheduledCashflows,@Schema(types={"null"}) Object settlementPattern,
        @Schema(types={"null"}) Object assumptions,
        Versions versions,OffsetDateTime sourceWatermark,Diagnostic diagnostic) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record TrainingPeriod(LocalDate from,LocalDate through) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record DataQuality(String revenueCoverage,Boolean currentMonthComplete,
        String costCoverage,String cashCoverage) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record ValidationFold(String month,long actualRevenue,long predictedRevenue,
        LocalDate trainingFrom,LocalDate trainingThrough) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record ModelValidation(String model,List<ValidationFold> folds,
        BigDecimal mae,BigDecimal wape) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record ForecastBasis(OffsetDateTime asOf,String baseMonth,String modelVersion,
        String assumptionVersion,TrainingPeriod trainingPeriod,String model,List<ModelValidation> validation,String selectionReason,
        String sourceScope,DataQuality dataQuality,List<String> limitations) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    public record Summary(@Schema(nullable=true,types={"integer","null"}) Long endingBalance) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    @Schema(name="TwinCostComponent") public record CostComponent(String componentId,String driver,String category,
        @Schema(nullable=true,types={"integer","null"}) Long amount,BigDecimal rate,LocalDate effectiveFrom,LocalDate effectiveTo,String source) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    public record OperatingExpense(String month,@Schema(nullable=true,types={"integer","null"}) Long amount,String dataStatus,
        List<String> componentIds,List<String> excludedComponentIds) {}
    @JsonIgnoreProperties(ignoreUnknown=true) public record MonthlyStatus(String revenue,String cost,String cash) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    @Schema(name="TwinMonthly") public record Monthly(String month,@Schema(nullable=true,types={"integer","null"}) Long revenue,
        @Schema(nullable=true,types={"integer","null"}) Long cost,@Schema(nullable=true,types={"integer","null"}) Long cashIn,
        @Schema(nullable=true,types={"integer","null"}) Long cashOut,@Schema(nullable=true,types={"integer","null"}) Long netCashFlow,
        @Schema(nullable=true,types={"integer","null"}) Long endingBalance,MonthlyStatus dataStatus,String confidence,List<String> assumptions) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    @Schema(name="TwinCurrentMonthBasis") public record CurrentMonthBasis(String month,@Schema(nullable=true,types={"integer","null"}) Long monthStartBalance,
        OffsetDateTime actualThrough,@Schema(nullable=true,types={"integer","null"}) Long actualCashIn,
        @Schema(nullable=true,types={"integer","null"}) Long actualCashOut,
        @Schema(nullable=true,types={"integer","null"}) Long expectedCashIn,
        @Schema(nullable=true,types={"integer","null"}) Long expectedCashOut,String dataStatus) {}
    @JsonIgnoreProperties(ignoreUnknown=true) @JsonInclude(JsonInclude.Include.ALWAYS)
    @Schema(name="TwinBaselineResponse") public record Baseline(String businessId,String storeId,Long twinVersion,OffsetDateTime asOf,
        LocalDate baseDate,String availability,Boolean simulationReady,List<String> limitations,String baselineId,String baseMonth,
        ForecastBasis forecastBasis,String engineVersion,@Schema(nullable=true,types={"integer","null"}) Long minimumReserveAmount,Summary summary,
        @Schema(types={"null"}) Object dailyRisk,@Schema(types={"null"}) Object monthlyRisk,
        List<CostComponent> costComponents,List<OperatingExpense> baselineOperatingExpenseMonthly,
        List<Monthly> monthly,Object daily,CurrentMonthBasis currentMonthBasis,String notice) {}
}
