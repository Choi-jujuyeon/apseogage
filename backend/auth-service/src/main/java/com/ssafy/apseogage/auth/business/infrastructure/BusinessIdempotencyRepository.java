package com.ssafy.apseogage.auth.business.infrastructure;

import com.ssafy.apseogage.auth.business.domain.BusinessIdempotency;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

public interface BusinessIdempotencyRepository
		extends JpaRepository<BusinessIdempotency, UUID> {

	@EntityGraph(attributePaths = "business")
	Optional<BusinessIdempotency> findByIdempotencyKey(UUID idempotencyKey);
}
