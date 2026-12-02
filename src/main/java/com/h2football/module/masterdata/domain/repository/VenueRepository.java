package com.h2football.module.masterdata.domain.repository;

import com.h2football.module.masterdata.domain.model.Venue;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepository extends JpaRepository<Venue, Long> {
  Optional<Venue> findBySlug(String slug);
}
