package com.ssafy.apseogage.financial.anomaly;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ssafy.apseogage.financial.anomaly.application.AnomalyDetectionService;
import com.ssafy.apseogage.financial.anomaly.infrastructure.AnomalyEvidenceReader;
import com.ssafy.apseogage.financial.anomaly.infrastructure.AnomalyEvidenceReader.*;
import com.ssafy.apseogage.financial.anomaly.infrastructure.AnomalyStore;
import com.ssafy.apseogage.financial.anomaly.infrastructure.AnomalyStore.Policy;
import com.ssafy.apseogage.financial.outbox.application.OutboxAppender;
import com.ssafy.apseogage.financial.twin.domain.BaselineInput.PosObservation;
import com.ssafy.apseogage.financial.twin.domain.TwinScope;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class AnomalyDetectionServiceTest {
    private final Instant now=Instant.parse("2026-09-19T03:00:00Z");
    private final TwinScope scope=new TwinScope(10L,11L);
    private final AnomalyEvidenceReader reader=mock(AnomalyEvidenceReader.class);
    private final AnomalyStore store=mock(AnomalyStore.class);
    private final OutboxAppender outbox=mock(OutboxAppender.class);
    private final AnomalyDetectionService service=new AnomalyDetectionService(reader,store,outbox);

    @Test void unrelatedUnknownWithdrawalsDoNotBecomeAnExpenseCategory() {
        capture(expenses("UNKNOWN"));
        verify(store,never()).save(any(),anyLong(),any(),anyMap(),any(),any());
        verifyNoInteractions(outbox);
    }

    @Test void classifiedExpenseWithTheSameAmountsStillTriggers() {
        capture(expenses("OTHER"));
        verify(store).save(eq(scope),eq(1L),argThat(p->p.type().equals("LARGE_EXPENSE")),anyMap(),any(),eq(now));
    }

    @Test void missingPosChannelForAnEntireMonthDoesNotCreateMaterialSpike() {
        capture(material(true));
        verify(store,never()).save(any(),anyLong(),any(),anyMap(),any(),any());
        verifyNoInteractions(outbox);
    }

    @Test void materialSpikeWithIdenticalMonthlyChannelsStillTriggers() {
        capture(material(false));
        verify(store).save(eq(scope),eq(1L),argThat(p->p.type().equals("MATERIAL_COST_RATIO_SPIKE")),anyMap(),any(),eq(now));
    }

    private Facts expenses(String category) {
        LocalDate day=LocalDate.of(2026,9,18);
        var cash=new ArrayList<Cash>();
        for(int i=1;i<=10;i++)cash.add(new Cash("sample_"+i,day.minusDays(i),"OUT",30000,category));
        cash.add(new Cash("candidate",day,"OUT",100000,category));
        return new Facts(List.of(),cash,List.of(),List.of(),false,false,null);
    }

    private Facts material(boolean missingChannel) {
        var pos=new ArrayList<PosObservation>();
        for(var month:List.of(YearMonth.of(2026,7),YearMonth.of(2026,8))) {
            for(int day=1;day<=month.lengthOfMonth();day++) {
                pos.add(observation(pos.size()+1,month.atDay(day),"CARD"));
                if(missingChannel && month.getMonthValue()==7)
                    pos.add(observation(pos.size()+1,month.atDay(day),"CASH"));
            }
        }
        var cash=List.of(new Cash("old_material",LocalDate.of(2026,7,10),"OUT",missingChannel?620000:310000,"MATERIAL_COST"),
                new Cash("material",LocalDate.of(2026,8,10),"OUT",620000,"MATERIAL_COST"));
        return new Facts(pos,cash,List.of(),List.of(),true,true,null);
    }

    private PosObservation observation(long id,LocalDate day,String channel) {
        return new PosObservation(id,1L,null,scope.storeId(),day,channel,100000,true,false,false,now.minusSeconds(1));
    }

    private void capture(Facts facts) {
        var policies=new HashMap<String,Policy>();
        policy(policies,"SALES_DROP","-0.15",3);
        policy(policies,"MATERIAL_COST_RATIO_SPIKE","0.03",2);
        policy(policies,"SETTLEMENT_DELAY","1",1);
        policy(policies,"SETTLEMENT_AMOUNT_MISMATCH","0",1);
        policy(policies,"RECURRING_COST_CHANGED","0.05",2);
        policy(policies,"LARGE_EXPENSE","3",10);
        policy(policies,"FORECAST_DEVIATION","0.30",1);
        when(reader.read(scope,1L,now)).thenReturn(facts);
        when(store.policies(scope,now)).thenReturn(policies);
        service.capture(scope,1L,1L,now);
    }

    private void policy(Map<String,Policy> policies,String type,String threshold,int samples) {
        policies.put(type,new Policy(policies.size()+1,type,new BigDecimal(threshold),samples,true));
    }
}
