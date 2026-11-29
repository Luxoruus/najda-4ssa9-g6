package com.najda.ambulancedispatch.repository;

import com.najda.ambulancedispatch.entity.Ambulance;
import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import com.najda.ambulancedispatch.entity.AmbulanceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AmbulanceRepository extends JpaRepository<Ambulance, Long> {

    boolean existsByPlateNumberIgnoreCase(String plateNumber);

    Optional<Ambulance> findByPlateNumberIgnoreCase(String plateNumber);

    boolean existsByCrewId(Long crewId);

    boolean existsByCrewIdAndIdNot(Long crewId, Long id);

    Optional<Ambulance> findByCrewId(Long crewId);

    List<Ambulance> findByStatus(AmbulanceStatus status);

    long countByStatus(AmbulanceStatus status);

    @Query("""
            SELECT a FROM Ambulance a
            LEFT JOIN FETCH a.crew
            WHERE (:status IS NULL OR a.status = :status)
              AND (:type IS NULL OR a.type = :type)
            ORDER BY a.id ASC
            """)
    List<Ambulance> search(@Param("status") AmbulanceStatus status, @Param("type") AmbulanceType type);

    /**
     * Exact PostGIS nearest-available query (Dossier 6.5):
     * - active crew joined on crew_id
     * - last position updated within 5 minutes
     * - ST_DWithin & ST_Distance in meters on WGS84 geography (lng, lat order!)
     * - FOR UPDATE OF a SKIP LOCKED to prevent concurrent double-booking
     */
    @Query(value = """
            SELECT a.* FROM ambulance a
            JOIN crew c ON c.id = a.crew_id AND c.active = true
            WHERE a.status = 'AVAILABLE'
              AND a.last_position_at > now() - interval '5 minutes'
              AND ST_DWithin(
                  a.location::geography,
                  ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography,
                  :radiusMeters
              )
            ORDER BY ST_Distance(
                a.location::geography,
                ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography
            )
            LIMIT 1
            FOR UPDATE OF a SKIP LOCKED
            """, nativeQuery = true)
    Optional<Ambulance> findNearestAvailablePostGis(
            @Param("lat") double lat,
            @Param("lng") double lng,
            @Param("radiusMeters") double radiusMeters);
}
