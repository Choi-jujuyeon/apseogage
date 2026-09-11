package com.ssafy.apseogage.simulation.card.domain;

import com.ssafy.apseogage.simulation.common.error.*;
import java.math.BigDecimal;
import java.util.Map;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Validates stored payment objects without changing their JSON or inventing missing values. */
final class CardPaymentTerms {
    private static final JsonMapper JSON=JsonMapper.builder().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build();
    private CardPaymentTerms() {}

    @SuppressWarnings("unchecked")
    static boolean complete(CardEffectSnapshot effect) {
        String raw=effect.paymentTerms();
        boolean required="AMOUNT".equals(effect.unit()) && "OUT".equals(effect.direction());
        if (raw==null) return !required;
        if (!required) invalid();
        try {
            Map<String,Object> fields=JSON.readValue(raw,Map.class);
            if (fields==null) invalid();
            Object mode=fields.get("mode"), months=fields.get("installmentMonths"), upfront=fields.get("upfrontRate");
            if (mode!=null && !"LUMP_SUM".equals(mode) && !"INSTALLMENT".equals(mode)) invalid();
            Integer count=months==null?null:number(months).intValueExact();
            BigDecimal ratio=upfront==null?null:number(upfront);
            if (count!=null && count<1) invalid();
            if (ratio!=null && (ratio.signum()<0 || ratio.compareTo(BigDecimal.ONE)>=0)) invalid();
            if ("LUMP_SUM".equals(mode) && ((count!=null && count!=1) || (ratio!=null && ratio.signum()!=0))) invalid();
            if ("INSTALLMENT".equals(mode) && ("RECURRING".equals(effect.effectType()) || (count!=null && count<2))) invalid();
            return mode!=null && count!=null && ratio!=null;
        } catch (BusinessException ex) { throw ex; }
        catch (RuntimeException ex) { invalid(); return false; }
    }
    private static BigDecimal number(Object value) {
        if (!(value instanceof Number)) invalid();
        return new BigDecimal(value.toString());
    }
    private static void invalid() { throw new BusinessException(ErrorCode.VALIDATION_ERROR); }
}
