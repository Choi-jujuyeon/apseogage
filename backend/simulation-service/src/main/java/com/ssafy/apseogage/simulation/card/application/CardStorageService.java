package com.ssafy.apseogage.simulation.card.application;

import java.time.*;
import java.util.*;
import java.util.function.UnaryOperator;
import com.ssafy.apseogage.simulation.card.domain.*;
import com.ssafy.apseogage.simulation.card.infrastructure.JdbcCardSnapshotRepository;
import com.ssafy.apseogage.simulation.scenario.infrastructure.JdbcScenarioVersionRepository;
import com.ssafy.apseogage.simulation.common.api.PublicId;
import com.ssafy.apseogage.simulation.common.error.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** BE-029 internal use cases. Caller must already possess verified Auth/Gateway scope; no public route is registered. */
@Service
public class CardStorageService {
    public record Scope(long userId, long businessId, long storeId) {
        public Scope {
            if (userId<=0 || businessId<=0 || storeId<=0) throw new IllegalArgumentException("Positive verified scope required");
        }
    }
    public record Snapshot(long scenarioVersion, List<CardSnapshot> cards, Map<String,List<String>> missingFields) {
        public Snapshot { cards=List.copyOf(cards); missingFields=Map.copyOf(missingFields); }
    }
    private final JdbcCardSnapshotRepository cards;
    private final JdbcScenarioVersionRepository versions;
    private final Clock clock;
    public CardStorageService(JdbcCardSnapshotRepository cards, JdbcScenarioVersionRepository versions, Clock clock) {
        this.cards=cards; this.versions=versions; this.clock=clock;
    }
    @Transactional(readOnly=true)
    public Snapshot read(Scope scope, String scenarioId) {
        var version=versions.current(scope.businessId(),scope.storeId(),scenarioId,false);
        return snapshot(version.versionNo(),cards.findAll(version.versionId()));
    }
    @Transactional(readOnly=true)
    public Snapshot readVersion(Scope scope, String scenarioId, long version) {
        var found=versions.historical(scope.businessId(),scope.storeId(),scenarioId,version);
        return snapshot(found.versionNo(),cards.findAll(found.versionId()));
    }
    @Transactional
    public Snapshot add(Scope scope, String scenarioId, long expectedVersion, CardSnapshot input) {
        return mutate(scope,scenarioId,expectedVersion,list -> {
            if (input.cardId()!=null || input.effects().stream().anyMatch(e->e.effectId()!=null)) invalid();
            var now=OffsetDateTime.now(clock);
            var card=input.toBuilder().cardId(PublicId.generate(PublicId.Prefix.CARD).value())
                    .createdAt(now).updatedAt(now).effects(identifyEffects(input.effects(),List.of(),now)).build();
            list.add(CardInputValidator.prepare(card));
            return list;
        });
    }
    @Transactional
    public Snapshot update(Scope scope, String scenarioId, long expectedVersion, String cardId, CardPatch patch) {
        return mutate(scope,scenarioId,expectedVersion,list -> {
            int index=indexOf(list,cardId);
            CardSnapshot previous=list.get(index);
            CardSnapshot changed=merge(previous,patch);
            var now=OffsetDateTime.now(clock);
            changed=changed.toBuilder().effects(identifyEffects(changed.effects(),previous.effects(),now)).updatedAt(now).build();
            list.set(index,CardInputValidator.prepare(changed));
            return list;
        });
    }
    @Transactional
    public Snapshot delete(Scope scope, String scenarioId, long expectedVersion, String cardId) {
        return mutate(scope,scenarioId,expectedVersion,list -> { list.remove(indexOf(list,cardId)); return list; });
    }
    private Snapshot mutate(Scope scope,String scenarioId,long expectedVersion,UnaryOperator<List<CardSnapshot>> edit) {
        var old=versions.current(scope.businessId(),scope.storeId(),scenarioId,true);
        if (old.versionNo()!=expectedVersion) throw new BusinessException(ErrorCode.VERSION_CONFLICT);
        if (!"DRAFT".equals(old.status())) invalid(); // Other lifecycle edits await BE-038/043 contract.
        var updated=edit.apply(new ArrayList<>(cards.findAll(old.versionId())));
        var now=OffsetDateTime.now(clock);
        var next=versions.copy(old,scope.userId(),now);
        for (var card : updated) {
            // Summaries from an older scenario version cannot describe the new input.
            cards.insert(next.versionId(),card.toBuilder().aiImpactSummary(null).aiSummaryStatus("NONE").build(),now);
        }
        versions.advance(old,next,now);
        return snapshot(next.versionNo(),cards.findAll(next.versionId()));
    }
    private static Snapshot snapshot(long version,List<CardSnapshot> cards) {
        var missing=new LinkedHashMap<String,List<String>>();
        for (var card:cards) missing.put(card.cardId(),CardInputValidator.missingFields(card));
        return new Snapshot(version,cards,missing);
    }
    private static int indexOf(List<CardSnapshot> cards,String id) {
        for (int i=0;i<cards.size();i++) if (Objects.equals(cards.get(i).cardId(),id)) return i;
        throw BusinessException.notFound();
    }
    private static List<CardEffectSnapshot> identifyEffects(List<CardEffectSnapshot> requested,
            List<CardEffectSnapshot> previous,OffsetDateTime now) {
        var existing=new HashMap<String,CardEffectSnapshot>();
        for (var effect:previous) existing.put(effect.effectId(),effect);
        var seen=new HashSet<String>();
        var result=new ArrayList<CardEffectSnapshot>();
        for (var effect:requested) {
            if (effect.effectId()==null) {
                result.add(effect.toBuilder().effectId(PublicId.generate(PublicId.Prefix.CARD_EFFECT).value()).createdAt(now).build());
            } else {
                var original=existing.get(effect.effectId());
                if (original==null) throw BusinessException.notFound();
                if (!seen.add(effect.effectId())) invalid();
                result.add(effect.toBuilder().createdAt(original.createdAt()).build());
            }
        }
        return List.copyOf(result);
    }
    private static CardSnapshot merge(CardSnapshot original,CardPatch p) {
        Objects.requireNonNull(p,"patch");
        var b=original.toBuilder();
        boolean unlock=p.locked()!=null && Boolean.FALSE.equals(p.locked().value());
        boolean move=(p.scheduleMode()!=null && !Objects.equals(p.scheduleMode().value(),original.scheduleMode()))
                || (p.executionMonths()!=null && !Objects.equals(p.executionMonths().value(),original.executionMonths()))
                || (p.allowedMonths()!=null && !Objects.equals(p.allowedMonths().value(),original.allowedMonths()))
                || (p.runDurationMonths()!=null && !Objects.equals(p.runDurationMonths().value(),original.runDurationMonths()));
        if (original.locked() && !unlock && move) throw new BusinessException(ErrorCode.CARD_LOCKED);
        if (p.title()!=null) b.title(nonNull(p.title()));
        if (p.locked()!=null) b.locked(nonNull(p.locked()));
        if (p.enabled()!=null) b.enabled(nonNull(p.enabled()));
        if (p.userConfirmed()!=null) b.userConfirmed(nonNull(p.userConfirmed()));
        if (p.runDurationMonths()!=null) b.runDurationMonths(p.runDurationMonths().value());
        if (p.scheduleMode()!=null) {
            String mode=nonNull(p.scheduleMode());
            b.scheduleMode(mode);
            if (!Objects.equals(mode,original.scheduleMode())) {
                if ("USER_SELECTED".equals(mode)) b.allowedMonths(List.of()).allowedMonthStart(null).allowedMonthEnd(null);
                if ("AUTO_PLACED".equals(mode)) b.executionMonths(List.of());
            }
        }
        if (p.effects()!=null) b.effects(nonNull(p.effects()));
        if (p.executionMonths()!=null) b.executionMonths(nonNull(p.executionMonths()));
        if (p.allowedMonths()!=null) b.allowedMonths(nonNull(p.allowedMonths()));
        return b.build();
    }
    private static <T> T nonNull(CardPatch.Change<T> value) { if (value.value()==null) invalid(); return value.value(); }
    private static void invalid() { throw new BusinessException(ErrorCode.VALIDATION_ERROR); }
}
