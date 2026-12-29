package com.flowguard.discovery;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ApiSpecRepository extends JpaRepository<ApiSpec, Long> {

    /** Only the id, so that we do not load a file of up to 2 MB just to list endpoints. */
    @Query("SELECT max(s.id) FROM ApiSpec s WHERE s.projectId = :projectId")
    Optional<Long> findLatestId(Long projectId);
}
