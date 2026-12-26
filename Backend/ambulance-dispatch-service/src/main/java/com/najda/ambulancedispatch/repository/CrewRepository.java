package com.najda.ambulancedispatch.repository;

import com.najda.ambulancedispatch.entity.Crew;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CrewRepository extends JpaRepository<Crew, Long> {

    @Query("""
            SELECT DISTINCT c FROM Crew c
            LEFT JOIN FETCH c.members
            LEFT JOIN FETCH c.ambulance
            WHERE (:active IS NULL OR c.active = :active)
            ORDER BY c.id ASC
            """)
    List<Crew> search(@Param("active") Boolean active);

    @Query("""
            SELECT DISTINCT c FROM Crew c
            JOIN c.members m
            LEFT JOIN FETCH c.ambulance
            WHERE c.active = true AND m.keycloakUserId = :keycloakUserId
            """)
    Optional<Crew> findActiveByMemberKeycloakUserId(@Param("keycloakUserId") String keycloakUserId);
}
