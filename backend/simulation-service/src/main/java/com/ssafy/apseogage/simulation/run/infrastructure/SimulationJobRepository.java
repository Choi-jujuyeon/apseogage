package com.ssafy.apseogage.simulation.run.infrastructure;

import com.ssafy.apseogage.simulation.run.domain.SimulationJob;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SimulationJobRepository extends JpaRepository<SimulationJob, Long> {

	/** 외부에는 publicJobId 만 노출하므로 조회도 이 값으로 한다. */
	Optional<SimulationJob> findByPublicJobId(UUID publicJobId);

	Optional<SimulationJob> findByIdempotencyKey(String idempotencyKey);
}
