package com.h2football.module.workflow.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.workflow.application.SeasonDataCoverageService.CoverageGap;
import com.h2football.module.workflow.application.SeasonDataCoverageService.MissingDataType;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class SeasonDataCoverageServiceTest {
  @Mock private JdbcTemplate jdbcTemplate;

  private SeasonDataCoverageService service;

  @BeforeEach
  void setUp() {
    service = new SeasonDataCoverageService(jdbcTemplate);
  }

  @Test
  void returnsPagedMissingDataByStream() {
    Instant kickoff = Instant.parse("2026-11-19T18:00:00Z");
    CoverageGap gap =
        new CoverageGap(501L, kickoff, 12, 10L, 20L, 2, 1, MissingDataType.EXPECTED_GOALS);
    when(jdbcTemplate.queryForObject(anyString(), org.mockito.ArgumentMatchers.eq(Integer.class),
            any(Object[].class)))
        .thenReturn(7);
    when(jdbcTemplate.query(
            anyString(),
            org.mockito.ArgumentMatchers.<RowMapper<CoverageGap>>any(),
            any(Object[].class)))
        .thenReturn(List.of(gap));

    var page = service.inspect(42L, Provider.SOFASCORE, 5, 0);

    assertThat(page.seasonId()).isEqualTo(42L);
    assertThat(page.totalGaps()).isEqualTo(7);
    assertThat(page.gaps()).containsExactly(gap);
    assertThat(page.hasMore()).isTrue();
  }

  @Test
  void returnsEmptyPageWhenNoCoverageGapsExist() {
    when(jdbcTemplate.queryForObject(anyString(), org.mockito.ArgumentMatchers.eq(Integer.class),
            any(Object[].class)))
        .thenReturn(0);
    when(jdbcTemplate.query(
            anyString(),
            org.mockito.ArgumentMatchers.<RowMapper<CoverageGap>>any(),
            any(Object[].class)))
        .thenReturn(List.of());

    var page = service.inspect(42L, Provider.SOFASCORE, 50, 0);

    assertThat(page.totalGaps()).isZero();
    assertThat(page.gaps()).isEmpty();
    assertThat(page.hasMore()).isFalse();
  }

  @Test
  void rejectsInvalidSeasonAndPagination() {
    assertThatThrownBy(() -> service.inspect(0L, Provider.SOFASCORE, 50, 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.inspect(42L, Provider.SOFASCORE, 201, 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.inspect(42L, Provider.SOFASCORE, 50, -1))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
