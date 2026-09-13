package com.ssafy.apseogage.simulation.scenario.infrastructure;

import com.ssafy.apseogage.simulation.common.error.BusinessException;
import java.time.OffsetDateTime;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;

/** Scenario-row serialization and immutable version copy inside the caller's transaction. */
@Repository
public class JdbcScenarioVersionRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public JdbcScenarioVersionRepository(DataSource source) { jdbc = new NamedParameterJdbcTemplate(source); }
    public record Version(long scenarioId, long versionId, long versionNo, String status) {}

    public Version current(long business, long store, String scenario, boolean lock) {
        // Lock the pointer first, then read the version in a fresh statement snapshot.
        // A joined FOR UPDATE can lose its old-version join after waiting for another editor.
        record Pointer(long scenarioId, Long versionId, String status) {}
        var pointer = jdbc.query("""
                SELECT s.scenario_id,s.status,s.current_version_id FROM simulation.scenario s
                WHERE s.business_id=:business AND s.store_id=:store AND s.public_id=:scenario AND s.deleted_at IS NULL
                """ + (lock ? " FOR UPDATE OF s" : ""),
                Map.of("business",business,"store",store,"scenario",scenario),
                (rs,row)->new Pointer(rs.getLong("scenario_id"),rs.getObject("current_version_id",Long.class),rs.getString("status")))
                .stream().findFirst().orElseThrow(BusinessException::notFound);
        if (pointer.versionId()==null) throw BusinessException.notFound();
        return jdbc.query("""
                SELECT scenario_version_id,version_no FROM simulation.scenario_version
                WHERE scenario_id=:scenario AND scenario_version_id=:version
                """,Map.of("scenario",pointer.scenarioId(),"version",pointer.versionId()),
                (rs,row)->new Version(pointer.scenarioId(),rs.getLong("scenario_version_id"),rs.getLong("version_no"),pointer.status()))
                .stream().findFirst().orElseThrow(BusinessException::notFound);
    }
    public Version historical(long business, long store, String scenario, long versionNo) {
        return jdbc.query("""
                SELECT s.scenario_id,s.status,v.scenario_version_id,v.version_no
                FROM simulation.scenario s JOIN simulation.scenario_version v ON v.scenario_id=s.scenario_id
                WHERE s.business_id=:business AND s.store_id=:store AND s.public_id=:scenario AND v.version_no=:version AND s.deleted_at IS NULL
                """,Map.of("business",business,"store",store,"scenario",scenario,"version",versionNo),
                (rs,row)->new Version(rs.getLong("scenario_id"),rs.getLong("scenario_version_id"),
                    rs.getLong("version_no"),rs.getString("status")))
                .stream().findFirst().orElseThrow(BusinessException::notFound);
    }
    public Version copy(Version previous, long userId, OffsetDateTime now) {
        var params = new MapSqlParameterSource("old",previous.versionId()).addValue("user",userId).addValue("now",now);
        Long id = jdbc.queryForObject("""
                INSERT INTO simulation.scenario_version
                (scenario_id,base_twin_version_id,version_no,operation_mode,wizard_step,created_at,created_by_user_id,
                 reserve_policy_type,reserve_floor_amount,reserve_basis,effective_reserve_amount,reserve_source,operating_policy,snapshot_name,horizon_months)
                SELECT scenario_id,base_twin_version_id,version_no+1,operation_mode,wizard_step,:now,:user,
                 reserve_policy_type,reserve_floor_amount,reserve_basis,effective_reserve_amount,reserve_source,operating_policy,
                 (SELECT name FROM simulation.scenario WHERE scenario_id=simulation.scenario_version.scenario_id),horizon_months
                FROM simulation.scenario_version WHERE scenario_version_id=:old
                RETURNING scenario_version_id
                """,params,Long.class);
        copyPolicies(previous.versionId(),id);
        return new Version(previous.scenarioId(),id,Math.addExact(previous.versionNo(),1),previous.status());
    }
    public Version copyTo(Version previous, long scenarioId, String name, long userId, OffsetDateTime now) {
        Long id = jdbc.queryForObject("""
                INSERT INTO simulation.scenario_version
                (scenario_id,base_twin_version_id,version_no,operation_mode,wizard_step,created_at,created_by_user_id,
                 reserve_policy_type,reserve_floor_amount,reserve_basis,effective_reserve_amount,reserve_source,operating_policy,snapshot_name,horizon_months)
                SELECT :scenario,base_twin_version_id,1,operation_mode,wizard_step,:now,:user,
                 reserve_policy_type,reserve_floor_amount,reserve_basis,effective_reserve_amount,reserve_source,operating_policy,:name,horizon_months
                FROM simulation.scenario_version WHERE scenario_version_id=:old
                RETURNING scenario_version_id
                """,new MapSqlParameterSource("old",previous.versionId()).addValue("scenario",scenarioId).addValue("name",name)
                    .addValue("user",userId).addValue("now",now),Long.class);
        copyPolicies(previous.versionId(),id);
        return new Version(scenarioId,id,1,"DRAFT");
    }
    private void copyPolicies(long old, long next) {
        jdbc.update("""
                INSERT INTO simulation.search_policy
                (scenario_version_id,fixed_conditions,searchable_variables,preferences,excluded_options,financial_constraints,
                 max_candidates,max_retries,created_at,reserve_policy_type,reserve_floor,reserve_basis)
                SELECT :next,fixed_conditions,searchable_variables,preferences,excluded_options,financial_constraints,
                 max_candidates,max_retries,created_at,reserve_policy_type,reserve_floor,reserve_basis
                FROM simulation.search_policy WHERE scenario_version_id=:old
                """,Map.of("old",old,"next",next));
    }
    public void advance(Version previous, Version next, OffsetDateTime now) {
        int updated = jdbc.update("""
                UPDATE simulation.scenario SET current_version_id=:next,updated_at=:now
                WHERE scenario_id=:scenario AND current_version_id=:old
                """,new MapSqlParameterSource("next",next.versionId()).addValue("old",previous.versionId())
                .addValue("scenario",previous.scenarioId()).addValue("now",now));
        if (updated != 1) throw new IllegalStateException("Scenario version pointer changed during locked transaction");
    }
}
