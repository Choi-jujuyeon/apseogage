package com.ssafy.apseogage.simulation.card.application;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.UnaryOperator;
import com.ssafy.apseogage.simulation.card.domain.*;
import com.ssafy.apseogage.simulation.card.infrastructure.JdbcCardSnapshotRepository;
import com.ssafy.apseogage.simulation.engine.domain.OperatingPolicy;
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
    private static final Set<String> SCHEDULE_MODES = Set.of("USER_SELECTED", "AUTO_PLACED");

    /**
     * CARD-07 승인 요청의 카드 1개분 (BE-032). {@code executionMonths}/{@code allowedMonths}는
     * 요청 그대로의 시작 월 raw 목록이다 — 저장 시 정렬하고(중복·회차 겹침은 거부, REVIEW HIGH-2·3)
     * {@code selectionSource}(이 move의 {@code scheduleMode})·{@code confirmed=true}·
     * {@code displayOrder}를 이 서비스가 채운다 (Spec §구현 범위 1-1).
     * {@code placementReason}은 CARD-06 연동 전까지 항상 {@code null}이다.
     *
     * <p>{@code scheduleMode}는 {@code card.md} CARD-07 계약의 두 값만 허용하고(REVIEW MEDIUM-2),
     * {@code runDurationMonths}는 계약상 필수(O)라 {@code null}이면 거부한다(REVIEW HIGH-5) —
     * 생략을 "기존 값 유지"로 해석하지 않는다. 값을 지우고 싶다면 CARD-03({@link #update})의
     * {@code CardPatch.Change.of(null)}을 쓴다.
     */
    public record TimelineMove(String cardId, String scheduleMode, List<YearMonth> executionMonths,
            List<YearMonth> allowedMonths, Integer runDurationMonths) {
        public TimelineMove {
            executionMonths = executionMonths == null ? List.of() : List.copyOf(executionMonths);
            allowedMonths = allowedMonths == null ? List.of() : List.copyOf(allowedMonths);
            if (!SCHEDULE_MODES.contains(scheduleMode)) invalid();
            if (runDurationMonths == null) invalid();
        }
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
                    .createdAt(now).updatedAt(now).effects(identifyEffects(input.effects(),List.of(),now))
                    .aiImpactSummary(null).aiSummaryStatus("NONE").build();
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
            // Summaries from an older scenario version cannot describe the new input — only this card's.
            changed=changed.toBuilder().effects(identifyEffects(changed.effects(),previous.effects(),now))
                    .aiImpactSummary(null).aiSummaryStatus("NONE").updatedAt(now).build();
            list.set(index,CardInputValidator.prepare(changed));
            return list;
        });
    }
    @Transactional
    public Snapshot delete(Scope scope, String scenarioId, long expectedVersion, String cardId) {
        return mutate(scope,scenarioId,expectedVersion,list -> { list.remove(indexOf(list,cardId)); return list; });
    }
    /**
     * CARD-07 타임라인 승인 (BE-032, FR-SCN-017·019·030, BR-047).
     * 여러 카드의 실행 일정을 {@code moves}로 한 번에 바꾸고, {@code operatingPolicy}가 있으면
     * 같은 트랜잭션에서 함께 저장한다 — 새 저장 경로가 아니라 기존 Copy-on-Write {@code mutate}를
     * 재사용한다(Spec §핵심 설계). 잠긴 카드의 일정을 바꾸려 하면 {@link #merge}가 이미
     * {@code CARD_LOCKED}를 던진다(BR-041).
     *
     * <p>{@code moves}가 비어 있고 {@code operatingPolicy}만 있으면 정책만 갱신한다(카드 재삽입은
     * 그대로 일어나되 내용은 바뀌지 않는다 — 기존 {@code mutate} 동작과 동일).
     */
    @Transactional
    public Snapshot applyTimeline(Scope scope, String scenarioId, long expectedVersion,
            List<TimelineMove> moves, OperatingPolicy operatingPolicy) {
        var seenCardIds = new HashSet<String>();
        for (var move : moves) if (!seenCardIds.add(move.cardId())) invalid(); // one move per card, no duplicates
        String policyJson = operatingPolicy == null ? null : operatingPolicy.toJson();
        return mutate(scope,scenarioId,expectedVersion,policyJson,list -> {
            var now=OffsetDateTime.now(clock);
            for (var move : moves) {
                int index=indexOf(list,move.cardId());
                CardSnapshot previous=list.get(index);
                CardSnapshot changed=merge(previous,toPatch(move,now));
                // Summaries from an older scenario version cannot describe the new input — only this card's.
                changed=changed.toBuilder().effects(identifyEffects(changed.effects(),previous.effects(),now))
                        .aiImpactSummary(null).aiSummaryStatus("NONE").updatedAt(now).build();
                list.set(index,CardInputValidator.prepare(changed));
            }
            return list;
        });
    }
    /**
     * Raw 시작 월을 정렬하고 selectionSource=이 move의 scheduleMode, confirmed=true로 채운다.
     * 중복 시작 월과 회차(runDurationMonths) 겹침은 확인 없이 병합하지 않고 거부한다(BR-047,
     * card.md CARD-07 §3 {@code 422 INVALID_EXECUTION_MONTHS}, REVIEW HIGH-2·3). 겹침 판정은
     * 두 월의 상대 간격({@link ChronoUnit#MONTHS})만 보므로 Twin 기준월이 필요 없다 — 12개월
     * 유효 기간 검사는 기준월이 있어야 해 execution-time({@link CardExecutionValidator})에 남긴다.
     *
     * <p>{@code AUTO_PLACED}의 실행 월이 이 move가 함께 저장하는 {@code allowedMonths} 밖이면
     * 저장 시점에 거부한다(BE-034 Spec §구현범위 4, BR-041·FR-SCN-023). 이 포함 검사는 두 집합의
     * 관계만 보므로 12개월 범위 검사와 달리 기준월이 필요 없다. {@code allowedMonths}가 비어
     * 있으면(허용 월을 아직 안 정한 초안) 검사하지 않는다.
     */
    private static CardPatch toPatch(TimelineMove move, OffsetDateTime now) {
        var schedule = schedule(move.scheduleMode(), move.executionMonths(), move.allowedMonths(), move.runDurationMonths(), now);
        return CardPatch.builder()
                .scheduleMode(CardPatch.Change.of(move.scheduleMode()))
                .executionMonths(CardPatch.Change.of(schedule.executionMonths()))
                .allowedMonths(CardPatch.Change.of(schedule.allowedMonths()))
                .runDurationMonths(CardPatch.Change.of(move.runDurationMonths()))
                .build();
    }
    /** 정렬·검증이 끝난 실행 일정. {@link #schedule}의 결과다. */
    public record Schedule(List<CardSnapshot.ExecutionMonth> executionMonths, List<CardSnapshot.AllowedMonth> allowedMonths) {
        public Schedule { executionMonths=List.copyOf(executionMonths); allowedMonths=List.copyOf(allowedMonths); }
    }
    /**
     * Raw 시작 월 목록을 저장 형태로 바꾸고 일정 규칙을 검사한다 — 위 {@link #toPatch} 주석의 규칙 그대로다.
     * CARD-07 승인과 CARD-02 카드 추가(공개 API 배선, S15P21A308-300)가 같은 판정을 받도록 한 곳에 둔다.
     * 두 경로가 따로 검사하면 같은 입력이 한쪽에선 {@code 422 INVALID_EXECUTION_MONTHS}, 다른 쪽에선
     * {@code 400}이 된다.
     *
     * <p>{@code runDurationMonths}가 {@code null}이면(일정 미선택 초안, CARD-02 {@code INCOMPLETE}) 회차
     * 겹침은 검사할 수 없으므로 건너뛴다. CARD-07은 {@link TimelineMove}가 {@code null}을 거부하므로
     * 이 분기를 타지 않는다.
     */
    public static Schedule schedule(String scheduleMode, List<YearMonth> executionMonths, List<YearMonth> allowedMonths,
            Integer runDurationMonths, OffsetDateTime now) {
        var execMonths = executionMonths.stream().sorted().toList();
        rejectDuplicates(execMonths);
        if (runDurationMonths != null) rejectOverlap(execMonths, runDurationMonths);
        if ("AUTO_PLACED".equals(scheduleMode) && !allowedMonths.isEmpty()
                && !new HashSet<>(allowedMonths).containsAll(execMonths)) {
            throw new BusinessException(ErrorCode.INVALID_EXECUTION_MONTHS);
        }
        var execs = new ArrayList<CardSnapshot.ExecutionMonth>();
        for (int i=0;i<execMonths.size();i++) {
            execs.add(new CardSnapshot.ExecutionMonth(execMonths.get(i),scheduleMode,true,now,null,i,now));
        }
        var allowed = allowedMonths.stream().sorted()
                .map(m -> new CardSnapshot.AllowedMonth(m,now)).toList();
        return new Schedule(execs, allowed);
    }
    private static void rejectDuplicates(List<YearMonth> sortedMonths) {
        for (int i=1;i<sortedMonths.size();i++) {
            if (sortedMonths.get(i).equals(sortedMonths.get(i-1))) {
                throw new BusinessException(ErrorCode.INVALID_EXECUTION_MONTHS);
            }
        }
    }
    private static void rejectOverlap(List<YearMonth> sortedMonths, int runDurationMonths) {
        for (int i=1;i<sortedMonths.size();i++) {
            if (ChronoUnit.MONTHS.between(sortedMonths.get(i-1),sortedMonths.get(i)) < runDurationMonths) {
                throw new BusinessException(ErrorCode.INVALID_EXECUTION_MONTHS);
            }
        }
    }
    private Snapshot mutate(Scope scope,String scenarioId,long expectedVersion,UnaryOperator<List<CardSnapshot>> edit) {
        return mutate(scope,scenarioId,expectedVersion,null,edit);
    }
    private Snapshot mutate(Scope scope,String scenarioId,long expectedVersion,String operatingPolicyJson,
            UnaryOperator<List<CardSnapshot>> edit) {
        var old=versions.current(scope.businessId(),scope.storeId(),scenarioId,true);
        if (old.versionNo()!=expectedVersion) throw new BusinessException(ErrorCode.VERSION_CONFLICT);
        if (!"DRAFT".equals(old.status())) invalid(); // Other lifecycle edits await BE-038/043 contract.
        var updated=edit.apply(new ArrayList<>(cards.findAll(old.versionId())));
        var now=OffsetDateTime.now(clock);
        var next=versions.copy(old,scope.userId(),now,operatingPolicyJson);
        // AI 요약 폐기는 각 edit 콜백이 실제로 건드린 카드에서만 한다(REVIEW MEDIUM-1) — 여기서
        // 일괄 초기화하면 이 호출과 무관한 카드의 요약까지 매번 사라진다.
        for (var card : updated) {
            cards.insert(next.versionId(),card,now);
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
