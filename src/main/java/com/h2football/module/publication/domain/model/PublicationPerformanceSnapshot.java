package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
    name = "publication_performance_snapshots",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_publication_performance_observation",
            columnNames = {"publication_id", "observed_at", "source"}))
public class PublicationPerformanceSnapshot extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "publication_id", nullable = false)
  private Publication publication;

  @Column(name = "observed_at", nullable = false)
  private Instant observedAt;

  @Column(nullable = false)
  private long views;

  @Column(nullable = false)
  private long reactions;

  @Column(nullable = false)
  private long forwards;

  @Column(nullable = false)
  private long comments;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 40)
  private PublicationPerformanceSource source;

  protected PublicationPerformanceSnapshot() {}

  public PublicationPerformanceSnapshot(
      Publication publication,
      Instant observedAt,
      long views,
      long reactions,
      long forwards,
      long comments,
      PublicationPerformanceSource source) {
    if (publication == null
        || publication.getId() == null
        || observedAt == null
        || source == null) {
      throw new IllegalArgumentException("Publication, observedAt and source are required");
    }
    if (views < 0 || reactions < 0 || forwards < 0 || comments < 0) {
      throw new IllegalArgumentException("Performance metrics cannot be negative");
    }
    this.publication = publication;
    this.observedAt = observedAt;
    this.views = views;
    this.reactions = reactions;
    this.forwards = forwards;
    this.comments = comments;
    this.source = source;
  }

  public Long getId() {
    return id;
  }

  public Publication getPublication() {
    return publication;
  }

  public Instant getObservedAt() {
    return observedAt;
  }

  public long getViews() {
    return views;
  }

  public long getReactions() {
    return reactions;
  }

  public long getForwards() {
    return forwards;
  }

  public long getComments() {
    return comments;
  }

  public PublicationPerformanceSource getSource() {
    return source;
  }
}
