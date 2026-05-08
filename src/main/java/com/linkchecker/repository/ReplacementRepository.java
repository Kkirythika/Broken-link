package com.linkchecker.repository;

import com.linkchecker.model.Replacement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReplacementRepository extends JpaRepository<Replacement, Long> {
    List<Replacement> findByScanSessionId(String sessionId);
    Optional<Replacement> findByOldUrl(String oldUrl);
    List<Replacement> findByReviewStatus(Replacement.ReviewStatus status);
}
