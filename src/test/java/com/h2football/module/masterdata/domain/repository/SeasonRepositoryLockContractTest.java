package com.h2football.module.masterdata.domain.repository;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.LockModeType;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Lock;

class SeasonRepositoryLockContractTest {

  @Test
  void matchIngestionLookupUsesPessimisticWriteLock() throws NoSuchMethodException {
    Method lookup = SeasonRepository.class.getMethod("findLockedById", Long.class);

    Lock lock = lookup.getAnnotation(Lock.class);

    assertThat(lock).isNotNull();
    assertThat(lock.value()).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
  }
}
