package com.ssafy.apseogage.simulation.scenario.infrastructure;

import com.ssafy.apseogage.simulation.common.error.BusinessException;
import com.ssafy.apseogage.simulation.common.error.ErrorCode;
import com.ssafy.apseogage.simulation.scenario.infrastructure.JdbcScenarioVersionRepository.Version;
import java.time.OffsetDateTime;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Writes only simulation-owned rows, inside the lifecycle application's transaction. */
@Repository
public class JdbcScenarioLifecycleRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public JdbcScenarioLifecycleRepository(DataSource source) { jdbc=new NamedParameterJdbcTemplate(source); }
    public record FinalResult(long resultId,long runId,long twinVersionId,OffsetDateTime completedAt) {}

    public void lockBusiness(long businessId) {
        // Shared by both Simulation instances. Take this before any scenario row lock.
        // Hash collisions only serialize unrelated businesses; they cannot weaken the unique constraint.
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended('simulation.scenario.lifecycle:' || CAST(:business AS text),0))",
                Map.of("business",businessId),(rs,row)->true);
    }

    public FinalResult finalResult(long business,long store,long version,String resultId) {
        record Candidate(FinalResult result,String type) {}
        var candidate=jdbc.query("""
                SELECT r.simulation_result_id,u.simulation_run_id,u.twin_version_id,u.completed_at,u.result_type
                FROM simulation.simulation_result r
                JOIN simulation.simulation_run u ON u.simulation_run_id=r.simulation_run_id
                JOIN simulation.simulation_job j ON j.simulation_job_id=u.simulation_job_id
                JOIN simulation.scenario_version v ON v.scenario_version_id=u.scenario_version_id
                WHERE r.public_id=:result AND u.scenario_version_id=:version
                  AND j.business_id=:business AND j.store_id=:store
                  AND u.twin_version_id=v.base_twin_version_id
                  AND u.status='SUCCEEDED' AND j.status='SUCCEEDED' AND u.completed_at IS NOT NULL
                """,new MapSqlParameterSource("result",resultId).addValue("version",version)
                    .addValue("business",business).addValue("store",store),
                (rs,row)->new Candidate(new FinalResult(rs.getLong("simulation_result_id"),rs.getLong("simulation_run_id"),
                    rs.getLong("twin_version_id"),rs.getObject("completed_at",OffsetDateTime.class)),rs.getString("result_type")))
                .stream().findFirst().orElseThrow(()->new BusinessException(ErrorCode.RESULT_NOT_FOUND));
        if("PREVIEW".equals(candidate.type())) throw new BusinessException(ErrorCode.PREVIEW_RESULT_NOT_SAVABLE);
        if(!"FINAL".equals(candidate.type())) throw new BusinessException(ErrorCode.RESULT_NOT_FOUND);
        return candidate.result();
    }

    public void save(Version current,String name,FinalResult result,String evaluationId,OffsetDateTime now) {
        jdbc.update("UPDATE simulation.scenario_evaluation SET is_current=false WHERE scenario_id=:scenario AND is_current",
                Map.of("scenario",current.scenarioId()));
        jdbc.update("""
                INSERT INTO simulation.scenario_evaluation
                  (scenario_id,scenario_version_id,simulation_run_id,simulation_result_id,twin_version_id,
                   evaluation_type,trigger_type,is_current,evaluated_at,created_at,public_id,is_stale)
                VALUES (:scenario,:version,:run,:result,:twin,'SAVED_SNAPSHOT','USER',true,:evaluated,:now,:public,false)
                """,new MapSqlParameterSource("scenario",current.scenarioId()).addValue("version",current.versionId())
                .addValue("run",result.runId()).addValue("result",result.resultId()).addValue("twin",result.twinVersionId())
                .addValue("evaluated",result.completedAt()).addValue("now",now).addValue("public",evaluationId));
        jdbc.update("UPDATE simulation.scenario SET status='SAVED',name=:name,updated_at=:now WHERE scenario_id=:scenario",
                new MapSqlParameterSource("name",name).addValue("now",now).addValue("scenario",current.scenarioId()));
    }

    public String savedResultId(Version current) {
        return jdbc.query("""
                SELECT r.public_id FROM simulation.scenario_evaluation e
                JOIN simulation.simulation_result r ON r.simulation_result_id=e.simulation_result_id
                JOIN simulation.simulation_run u ON u.simulation_run_id=r.simulation_run_id
                WHERE e.scenario_id=:scenario AND e.scenario_version_id=:version AND e.evaluation_type='SAVED_SNAPSHOT'
                  AND e.simulation_run_id=u.simulation_run_id AND e.twin_version_id=u.twin_version_id
                ORDER BY e.created_at,e.scenario_evaluation_id LIMIT 1
                """,Map.of("scenario",current.scenarioId(),"version",current.versionId()),(rs,row)->rs.getString("public_id"))
                .stream().findFirst().orElseThrow(()->new BusinessException(ErrorCode.RESULT_NOT_FOUND));
    }

    public String releaseActive(long businessId,OffsetDateTime now) {
        return jdbc.query("""
                UPDATE simulation.scenario SET status='SAVED',updated_at=:now
                WHERE business_id=:business AND status='ACTIVE' RETURNING public_id
                """,new MapSqlParameterSource("business",businessId).addValue("now",now),(rs,row)->rs.getString("public_id"))
                .stream().findFirst().orElse(null);
    }
    public void activate(long scenarioId,OffsetDateTime now) {
        jdbc.update("UPDATE simulation.scenario SET status='ACTIVE',activated_at=:now,updated_at=:now WHERE scenario_id=:scenario",
                new MapSqlParameterSource("scenario",scenarioId).addValue("now",now));
    }
    public void archive(long scenarioId,OffsetDateTime now) {
        jdbc.update("UPDATE simulation.scenario SET status='ARCHIVED',archived_at=:now,updated_at=:now WHERE scenario_id=:scenario",
                new MapSqlParameterSource("scenario",scenarioId).addValue("now",now));
    }
}
