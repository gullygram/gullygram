package com.gullygram.backend.repository;

import com.gullygram.backend.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {
    
    Optional<UserProfile> findByAlias(String alias);
    
    Optional<UserProfile> findByUserId(UUID userId);
    
    boolean existsByAlias(String alias);

    @Query(value = "SELECT p.* FROM user_profile p " +
           "WHERE p.alias ILIKE %:query% " +
           "LIMIT 20", nativeQuery = true)
    List<UserProfile> searchUsers(@Param("query") String query);

    @Query(value = "SELECT p.* FROM user_profile p " +
           "WHERE p.last_seen_lat IS NOT NULL AND p.last_seen_lon IS NOT NULL AND " +
           "(6371 * acos(cos(radians(:lat)) * cos(radians(p.last_seen_lat)) * cos(radians(p.last_seen_lon) - radians(:lon)) + sin(radians(:lat)) * sin(radians(p.last_seen_lat)))) < :radius", nativeQuery = true)
    List<UserProfile> findUsersNearLocation(@Param("lat") double lat, @Param("lon") double lon, @Param("radius") double radius);
}
