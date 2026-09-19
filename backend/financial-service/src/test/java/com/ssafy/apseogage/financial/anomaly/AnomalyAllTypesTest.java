package com.ssafy.apseogage.financial.anomaly;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ssafy.apseogage.financial.anomaly.application.AnomalyDetectionService;
import com.ssafy.apseogage.financial.anomaly.infrastructure.*;
import com.ssafy.apseogage.financial.anomaly.infrastructure.AnomalyEvidenceReader.*;
import com.ssafy.apseogage.financial.anomaly.infrastructure.AnomalyStore.Policy;
import com.ssafy.apseogage.financial.outbox.application.OutboxAppender;
import com.ssafy.apseogage.financial.twin.domain.*;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AnomalyAllTypesTest {
    private final AnomalyEvidenceReader reader=mock(AnomalyEvidenceReader.class);
    private final AnomalyStore store=mock(AnomalyStore.class);
    private final OutboxAppender outbox=mock(OutboxAppender.class);
    private final AnomalyDetectionService service=new AnomalyDetectionService(reader,store,outbox);
    private final TwinScope scope=new TwinScope(100,101L);
    private final Instant now=Instant.parse("2026-09-19T12:00:00Z");
    @Test void allSevenRulesEmitTypedFrozenEvidenceAndMissingMonthlyCoverageSuppressesOnlyMonthlyRules() {
        var policies=policies(); when(store.policies(scope,now)).thenReturn(policies);
        when(store.save(eq(scope),eq(2L),any(),anyMap(),any(),eq(now))).thenReturn(true);
        when(reader.read(scope,2,now)).thenReturn(facts(true));
        service.capture(scope,2,2,now);
        ArgumentCaptor<Map<String,Object>> payload=ArgumentCaptor.forClass(Map.class);
        verify(outbox,times(7)).append(eq("ANOMALY"),anyString(),eq("ANOMALY_DETECTED"),eq(100L),payload.capture(),eq(now));
        assertThat(payload.getAllValues().stream().map(p->p.get("alertType"))).containsExactlyInAnyOrderElementsOf(policies.keySet());
        for(var p:payload.getAllValues()) {
            assertThat(p.get("storeId")).isEqualTo(101L);
            assertThat(p.get("twinVersion")).isEqualTo(2L);
            assertThat(p.get("dedupKey")).isEqualTo("ANOMALY:"+p.get("anomalyId"));
            if(Set.of("SETTLEMENT_DELAY","MATERIAL_COST_RATIO_SPIKE").contains(p.get("alertType"))) {
                assertThat(p.get("previousValue")).isNull(); assertThat(p.get("currentValue")).isNull();
            }
        }
        clearInvocations(outbox); when(reader.read(scope,2,now)).thenReturn(facts(false)); service.capture(scope,2,2,now);
        verify(outbox,times(5)).append(anyString(),anyString(),anyString(),anyLong(),any(),any());
    }
    @Test void disabledPolicyAndDuplicateSaveCannotPublish() {
        var policies=new HashMap<>(policies()); var p=policies.get("LARGE_EXPENSE");
        policies.put(p.type(),new Policy(p.id(),p.type(),p.threshold(),p.samples(),false));
        when(store.policies(scope,now)).thenReturn(policies); when(reader.read(scope,2,now)).thenReturn(facts(true));
        when(store.save(eq(scope),eq(2L),any(),anyMap(),any(),eq(now))).thenReturn(false);
        service.capture(scope,2,2,now); verifyNoInteractions(outbox);
        verify(store,never()).save(any(),anyLong(),eq(policies.get("LARGE_EXPENSE")),anyMap(),any(),any());
    }
    @Test void sharedScopeNeverCreatesStoreAnomalies() {service.capture(TwinScope.shared(100),1,1,now);verifyNoInteractions(reader,store,outbox);}
    private Map<String,Policy> policies() {
        String[] types={"SALES_DROP","MATERIAL_COST_RATIO_SPIKE","SETTLEMENT_DELAY","SETTLEMENT_AMOUNT_MISMATCH","RECURRING_COST_CHANGED","LARGE_EXPENSE","FORECAST_DEVIATION"};
        String[] thresholds={"-.15",".03","1","0",".05","3",".30"}; int[] count={3,2,1,1,2,10,1};
        var result=new HashMap<String,Policy>(); for(int i=0;i<types.length;i++) result.put(types[i],new Policy(i+1,types[i],new BigDecimal(thresholds[i]),count[i],true)); return result;
    }
    private Facts facts(boolean covered) {
        var pos=new ArrayList<BaselineInput.PosObservation>(); LocalDate date=LocalDate.of(2026,7,1);long id=1;
        while(!date.isAfter(LocalDate.of(2026,9,18))) {pos.add(new BaselineInput.PosObservation(id++,1,null,101,date,"CARD",date.equals(LocalDate.of(2026,9,18))?85:100,true,false,false,now.minusSeconds(1)));date=date.plusDays(1);}
        var cash=new ArrayList<Cash>(); LocalDate day=LocalDate.of(2026,9,18);
        for(int i=1;i<=10;i++) cash.add(new Cash("cfe_sample"+i,day.minusDays(i),"OUT",30000,"OTHER"));
        cash.add(new Cash("cfe_large",day,"OUT",100000,"OTHER"));
        cash.add(new Cash("cfe_old_material",LocalDate.of(2026,7,15),"OUT",620,"MATERIAL_COST"));
        cash.add(new Cash("cfe_new_material",LocalDate.of(2026,8,15),"OUT",713,"MATERIAL_COST"));
        return new Facts(pos,cash,List.of(new Recurring("rec_fixed",100,110)),
            List.of(new Settlement("set_sample","cfe_settlement",100,90L,day.minusDays(1),"AMOUNT_MISMATCH")),covered,covered,1000L);
    }
}
