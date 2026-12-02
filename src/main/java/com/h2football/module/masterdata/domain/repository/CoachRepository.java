package com.h2football.module.masterdata.domain.repository;

import com.h2football.module.masterdata.domain.model.Coach;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CoachRepository extends JpaRepository<Coach, Long> {}
