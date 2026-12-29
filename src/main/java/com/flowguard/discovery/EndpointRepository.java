package com.flowguard.discovery;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EndpointRepository extends JpaRepository<Endpoint, Long> {

    Page<Endpoint> findBySpecId(Long specId, Pageable pageable);
}
