package com.ssafy.apseogage.financial.twin.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * 동결된 반복 패턴의 <b>다음 발생일</b>(조회 전용). S15P21A308-492.
 *
 * <p>기준 시각의 KST 날짜를 포함해 그 이후 첫 발생일을 낸다. 당일을 포함하는 것은
 * {@link PlannedCashProjector} 와 같은 규칙이다 — 오늘 나갈 돈은 아직 예정이다.
 *
 * <p>월 주기({@code MONTHLY})만 계산한다. 일·주·영업일 주기는 저장된 {@code expected_day} 가
 * 발생일을 정하지 않아 여기서는 {@code null} 이다. 지어내지 않는다.
 *
 * <p>이 값은 화면 안내용이며 {@code BaselineInput.scheduledCash()} 에 들어가지 않는다.
 * 계산 입력을 바꾸면 {@code cashComplete}·{@code availableCash} 가 달라지므로 그 경계를 지킨다.
 */
public final class RecurringNextDate {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int HORIZON_MONTHS = 24;

    private RecurringNextDate() {}

    public static LocalDate next(String frequency, int intervalValue, Integer dayOfMonth,
            LocalDate effectiveFrom, LocalDate effectiveTo, Instant asOf) {
        if (asOf == null || dayOfMonth == null || dayOfMonth < 1 || dayOfMonth > 31) return null;
        if (!"MONTHLY".equals(frequency) || intervalValue < 1) return null;
        var today = asOf.atZone(SEOUL).toLocalDate();
        var base = YearMonth.from(today);
        // 간격이 2 이상이면 시작 월에 맞춰 건너뛴다. 시작 월이 없으면 기준 월부터 센다.
        var anchor = effectiveFrom == null ? base : YearMonth.from(effectiveFrom);
        for (int i = 0; i <= HORIZON_MONTHS; i++) {
            var month = base.plusMonths(i);
            long distance = ChronoUnit.MONTHS.between(anchor, month);
            if (distance < 0 || distance % intervalValue != 0) continue;
            var date = month.atDay(Math.min(dayOfMonth, month.lengthOfMonth()));
            if (date.isBefore(today)) continue;
            if (effectiveFrom != null && date.isBefore(effectiveFrom)) continue;
            if (effectiveTo != null && date.isAfter(effectiveTo)) return null;
            return date;
        }
        return null;
    }
}
