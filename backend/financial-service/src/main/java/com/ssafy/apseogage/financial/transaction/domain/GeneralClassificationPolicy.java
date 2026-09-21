package com.ssafy.apseogage.financial.transaction.domain;

import java.util.*;
import java.util.regex.Pattern;

/** 320/AI-007: fixed vocabulary only. Never send merchant identities or raw text to AI. */
public final class GeneralClassificationPolicy {
    private GeneralClassificationPolicy() {}
    private static final Map<String, String> EXPENSE = Map.ofEntries(
        Map.entry("임대", "FIXED_OPEX"), Map.entry("월세", "FIXED_OPEX"), Map.entry("관리비", "FIXED_OPEX"),
        Map.entry("급여", "PAYROLL"), Map.entry("임금", "PAYROLL"), Map.entry("월급", "PAYROLL"), Map.entry("인건비", "PAYROLL"),
        Map.entry("리스", "FIXED_OPEX"), Map.entry("렌탈", "FIXED_OPEX"), Map.entry("전기요금", "FIXED_OPEX"),
        Map.entry("수도", "FIXED_OPEX"), Map.entry("가스", "FIXED_OPEX"), Map.entry("통신", "FIXED_OPEX"),
        Map.entry("인터넷", "FIXED_OPEX"), Map.entry("구독", "FIXED_OPEX"), Map.entry("정기결제", "FIXED_OPEX"),
        Map.entry("멤버십", "FIXED_OPEX"), Map.entry("월 이용료", "FIXED_OPEX"),
        Map.entry("식자재", "MATERIAL_COST"), Map.entry("원재료", "MATERIAL_COST"),
        Map.entry("광고비", "VARIABLE_OPEX"), Map.entry("수수료", "VARIABLE_OPEX"), Map.entry("이자", "FINANCE_COST"),
        Map.entry("세금", "TAX_ETC"), Map.entry("부가세", "TAX_ETC"), Map.entry("장비", "FACILITY"), Map.entry("기계", "FACILITY"));
    private static final List<String> WORDS = java.util.stream.Stream.concat(EXPENSE.keySet().stream(),
        java.util.stream.Stream.of("대출", "원리금", "상환", "이용료", "발주", "도매", "매출", "카드매출", "내부이체", "사업주입금", "사업주출금"))
        .distinct().sorted().toList();
    public static List<String> keywords(String description, String memo) {
        return WORDS.stream().filter(word -> {
            var token = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(word) + "(?![\\p{L}\\p{N}])");
            return description != null && token.matcher(description).find() || memo != null && token.matcher(memo).find();
        }).limit(8).toList();
    }
    public static String rule(String event, String source, String direction, List<String> words) {
        if ("POS_SALE".equals(event) && "POS".equals(source) && "IN".equals(direction)) return "SALES";
        if (!"BANK_TRANSACTION".equals(event) || !"BANK".equals(source)) return null;
        // Debt repayment may include principal and interest: one token must not decide the entire row.
        if (words.stream().anyMatch(Set.of("대출", "원리금", "상환")::contains)) return null;
        Set<String> candidates = new HashSet<>();
        for (String word : words) {
            if ("OUT".equals(direction) && EXPENSE.containsKey(word)) candidates.add(EXPENSE.get(word));
            if ("IN".equals(direction) && Set.of("매출", "카드매출").contains(word)) candidates.add("SALES");
            if (word.equals("내부이체")) candidates.add("INTERNAL_TRANSFER");
            if ("IN".equals(direction) && word.equals("사업주입금")) candidates.add("OWNER_INJECTION");
            if ("OUT".equals(direction) && word.equals("사업주출금")) candidates.add("OWNER_WITHDRAWAL");
        }
        return candidates.size() == 1 ? candidates.iterator().next() : null;
    }
    public static boolean compatible(String category, String direction) {
        if ("UNKNOWN".equals(category) || "INTERNAL_TRANSFER".equals(category)) return true;
        return "IN".equals(direction) ? Set.of("SALES", "OWNER_INJECTION").contains(category)
            : !Set.of("SALES", "OWNER_INJECTION").contains(category);
    }
}
