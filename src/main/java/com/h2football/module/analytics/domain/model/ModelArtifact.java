package com.h2football.module.analytics.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="analytics_model_artifacts",
    uniqueConstraints=@UniqueConstraint(name="uk_analytics_model_artifact_provider_version",columnNames={"provider","model_version"}),
    indexes=@Index(name="idx_analytics_model_artifact_checksum",columnList="sha256"))
public class ModelArtifact extends AuditableEntity {
  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @Enumerated(EnumType.STRING) @Column(nullable=false,length=40,updatable=false) private Provider provider;
  @Column(name="model_version",nullable=false,length=40,updatable=false) private String modelVersion;
  @Column(name="artifact_uri",nullable=false,length=1000,updatable=false) private String artifactUri;
  @Column(nullable=false,length=64,updatable=false) private String sha256;
  @Column(name="framework_name",nullable=false,length=80,updatable=false) private String frameworkName;
  @Column(name="runtime_version",length=40,updatable=false) private String runtimeVersion;
  @Column(name="registered_by",nullable=false,length=100,updatable=false) private String registeredBy;
  @Column(name="registered_at",nullable=false,updatable=false) private Instant registeredAt;
  protected ModelArtifact(){}
  public ModelArtifact(Provider provider,String version,String uri,String sha256,String framework,String runtime,String actor,Instant now){
    if(provider==null||version==null||version.isBlank()||version.trim().length()>40||uri==null||uri.isBlank()||uri.trim().length()>1000||sha256==null||!sha256.matches("(?i)[a-f0-9]{64}")||framework==null||framework.isBlank()||framework.trim().length()>80||runtime!=null&&runtime.trim().length()>40||actor==null||actor.isBlank()||actor.trim().length()>100||now==null)throw new IllegalArgumentException("Invalid immutable model artifact metadata");
    this.provider=provider;this.modelVersion=version.trim();this.artifactUri=uri.trim();this.sha256=sha256.toLowerCase();this.frameworkName=framework.trim();this.runtimeVersion=runtime==null||runtime.isBlank()?null:runtime.trim();this.registeredBy=actor.trim();this.registeredAt=now;
  }
  public Long getId(){return id;} public Provider getProvider(){return provider;} public String getModelVersion(){return modelVersion;}
  public String getArtifactUri(){return artifactUri;} public String getSha256(){return sha256;} public String getFrameworkName(){return frameworkName;}
  public String getRuntimeVersion(){return runtimeVersion;} public String getRegisteredBy(){return registeredBy;} public Instant getRegisteredAt(){return registeredAt;}
}
