package com.h2football.module.masterdata.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;

@Entity
@Table(
    name = "seasons",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_seasons_league_code",
            columnNames = {"league_id", "season_code"}))
public class Season extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "league_id", nullable = false)
  private League league;

  @Column(name = "season_code", nullable = false, length = 30)
  private String seasonCode;

  @Column(name = "display_name", nullable = false, length = 80)
  private String displayName;

  @Column(name = "start_date", nullable = false)
  private LocalDate startDate;

  @Column(name = "end_date", nullable = false)
  private LocalDate endDate;

  @Column(nullable = false, length = 20)
  private String status = "PLANNED";

  @Column(name = "is_current", nullable = false)
  private boolean current;

  protected Season() {}

  public Season(
      League league,
      String seasonCode,
      String displayName,
      LocalDate startDate,
      LocalDate endDate) {
    if (league == null) throw new IllegalArgumentException("league is required");
    if (startDate == null || endDate == null || endDate.isBefore(startDate))
      throw new IllegalArgumentException("A valid season date range is required");
    this.league = league;
    this.seasonCode = required(seasonCode, "seasonCode", 30);
    this.displayName = required(displayName, "displayName", 80);
    this.startDate = startDate;
    this.endDate = endDate;
  }

  public void updateProfile(String displayName) {
    if (displayName != null && !displayName.isBlank()) {
      this.displayName = required(displayName, "displayName", 80);
    }
  }

  public void updateLifecycle(String status, Boolean current) {
    if (status != null && !status.isBlank()) {
      String normalized = status.trim().toUpperCase();
      if (!java.util.Set.of("PLANNED", "ACTIVE", "COMPLETED", "CANCELLED").contains(normalized))
        throw new IllegalArgumentException("Unsupported season status: " + status);
      this.status = normalized;
    }
    if (current != null) this.current = current;
  }

  private static String required(String value, String field, int max) {
    if (value == null || value.isBlank())
      throw new IllegalArgumentException(field + " is required");
    String normalized = value.trim();
    if (normalized.length() > max)
      throw new IllegalArgumentException(field + " exceeds " + max + " characters");
    return normalized;
  }

  public Long getId() {
    return id;
  }

  public League getLeague() {
    return league;
  }

  public String getSeasonCode() {
    return seasonCode;
  }

  public String getDisplayName() {
    return displayName;
  }

  public LocalDate getStartDate() {
    return startDate;
  }

  public LocalDate getEndDate() {
    return endDate;
  }

  public String getStatus() {
    return status;
  }

  public boolean isCurrent() {
    return current;
  }
}
