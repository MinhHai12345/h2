package com.h2football.module.masterdata.domain.repository;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.domain.model.TeamSeasonStanding;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeamSeasonStandingRepository
    extends JpaRepository<TeamSeasonStanding, Long> {
  List<TeamSeasonStanding> findAllBySeasonIdAndProviderAndTableType(
      Long seasonId, Provider provider, String tableType);

  @Modifying
  @Query(
      "delete from TeamSeasonStanding standing "
          + "where standing.season.id = :seasonId "
          + "and standing.provider = :provider "
          + "and standing.tableType = :tableType")
  void deleteAllBySeasonIdAndProviderAndTableType(
      @Param("seasonId") Long seasonId,
      @Param("provider") Provider provider,
      @Param("tableType") String tableType);
}
