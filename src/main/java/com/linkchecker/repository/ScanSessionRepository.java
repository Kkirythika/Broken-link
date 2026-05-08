package com.linkchecker.repository;

import com.linkchecker.model.ScanSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanSessionRepository extends JpaRepository<ScanSession, String> {
    List<ScanSession> findAllByOrderByStartedAtDesc();
}
