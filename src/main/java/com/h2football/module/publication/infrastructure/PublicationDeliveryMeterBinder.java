package com.h2football.module.publication.infrastructure;

import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

@Component
public class PublicationDeliveryMeterBinder implements MeterBinder {
  private final PublicationRepository publications;

  public PublicationDeliveryMeterBinder(PublicationRepository publications) {
    this.publications = publications;
  }

  @Override
  public void bindTo(MeterRegistry registry) {
    for (PublicationStatus status : PublicationStatus.values()) {
      Gauge.builder(
              "h2.publication.deliveries",
              publications,
              repository -> repository.countByStatus(status))
          .description("Current publication count grouped by lifecycle status")
          .tag("status", status.name())
          .register(registry);
    }
  }
}
