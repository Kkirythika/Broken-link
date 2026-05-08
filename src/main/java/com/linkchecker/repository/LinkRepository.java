package com.linkchecker.repository;

import com.linkchecker.model.Link;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LinkRepository extends JpaRepository<Link, Long> {

    List<Link> findByScanSessionId(String sessionId);

    List<Link> findByScanSessionIdAndStatus(String sessionId, Link.LinkStatus status);

    @Query("SELECT l FROM Link l WHERE l.scanSessionId = :sessionId AND l.status = 'BROKEN'")
    List<Link> findBrokenLinksBySession(@Param("sessionId") String sessionId);

    @Query("SELECT l.status, COUNT(l) FROM Link l WHERE l.scanSessionId = :sessionId GROUP BY l.status")
    List<Object[]> countByStatusForSession(@Param("sessionId") String sessionId);

    @Query("SELECT SUBSTRING(l.originalUrl, 1, LOCATE('/', l.originalUrl, 9)) as domain, " +
           "COUNT(l) as total, " +
           "SUM(CASE WHEN l.status = 'BROKEN' THEN 1 ELSE 0 END) as broken " +
           "FROM Link l WHERE l.scanSessionId = :sessionId GROUP BY domain")
    List<Object[]> getDomainStats(@Param("sessionId") String sessionId);

    long countByScanSessionId(String sessionId);

    long countByScanSessionIdAndStatus(String sessionId, Link.LinkStatus status);
}
