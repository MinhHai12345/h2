package com.h2football.module.masterdata.domain.repository;

import com.h2football.module.masterdata.domain.model.CoachTeamMembership;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoachTeamMembershipRepository extends JpaRepository<CoachTeamMembership, Long> {}
