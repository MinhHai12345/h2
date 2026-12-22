package com.h2football.module.analytics.domain;
import static org.junit.jupiter.api.Assertions.*;
import com.h2football.module.analytics.domain.model.ModelArtifact;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Instant;
import org.junit.jupiter.api.Test;
class ModelArtifactTest {
  @Test void storesNormalizedChecksumAndImmutableMetadata(){
    ModelArtifact artifact=new ModelArtifact(Provider.SOFASCORE,"v2","s3://models/v2","A".repeat(64),"xgboost","1.7","operator",Instant.parse("2026-12-22T10:00:00Z"));
    assertEquals("a".repeat(64),artifact.getSha256());
    assertEquals("v2",artifact.getModelVersion());
    assertEquals("operator",artifact.getRegisteredBy());
  }
  @Test void rejectsInvalidChecksumAndMissingProvenance(){
    assertThrows(IllegalArgumentException.class,()->new ModelArtifact(Provider.SOFASCORE,"v2","s3://models/v2","not-a-checksum","xgboost",null,"operator",Instant.now()));
    assertThrows(IllegalArgumentException.class,()->new ModelArtifact(Provider.SOFASCORE,"v2","s3://models/v2","a".repeat(64),"xgboost",null," ",Instant.now()));
  }
}
