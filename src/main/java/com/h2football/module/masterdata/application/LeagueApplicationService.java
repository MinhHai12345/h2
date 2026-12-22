package com.h2football.module.masterdata.application;

import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import com.h2football.module.provider.standardization.ProviderDataStandardizer;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LeagueApplicationService {
  private final LeagueRepository leagues;

  public LeagueApplicationService(LeagueRepository leagues) {
    this.leagues = leagues;
  }

  public League create(String code, String name) {
    String normalizedCode = code.trim().toUpperCase();
    if (leagues.existsByCode(normalizedCode))
      throw new DuplicateMasterDataException("League code already exists: " + normalizedCode);
    return leagues.save(new League(normalizedCode, ProviderDataStandardizer.leagueName(name)));
  }

  @Transactional(readOnly = true)
  public List<League> findAll() {
    return leagues.findAll();
  }

  @Transactional(readOnly = true)
  public League get(Long id) {
    return leagues.findById(id).orElseThrow(() -> new MasterDataNotFoundException("League", id));
  }
}
