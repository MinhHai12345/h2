package com.h2football.module.masterdata.application;

import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TeamApplicationService {
  private final TeamRepository teams;

  public TeamApplicationService(TeamRepository teams) {
    this.teams = teams;
  }

  public Team create(String name) {
    String normalizedName = ProviderDataStandardizer.teamName(name);
    if (teams.existsByNameIgnoreCase(normalizedName))
      throw new DuplicateMasterDataException("Team already exists: " + normalizedName);
    return teams.save(new Team(normalizedName));
  }

  @Transactional(readOnly = true)
  public List<Team> findAll() {
    return teams.findAll();
  }

  @Transactional(readOnly = true)
  public Team get(Long id) {
    return teams.findById(id).orElseThrow(() -> new MasterDataNotFoundException("Team", id));
  }
}
