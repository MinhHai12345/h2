package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.provider.sofascore.SofaScoreProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreBrowserSessionManagerTest {
  private TestSessionManager manager;
  private SofaScoreSessionImpl session;

  @BeforeEach
  void setUp() {
    SofaScoreProperties properties = new SofaScoreProperties();
    properties.setEnabled(true);
    properties.setSessionIdleTimeoutMillis(300_000);
    session = mock(SofaScoreSessionImpl.class);
    when(session.isActive()).thenReturn(true);
    manager = new TestSessionManager(properties, session);
  }

  @AfterEach
  void tearDown() {
    manager.shutdown();
  }

  @Test
  void getSessionReturnsSameManagedSessionForEveryCaller() {
    SofaScoreSession first = manager.getSession();
    SofaScoreSession second = manager.getSession();

    assertThat(first).isSameAs(second);
    assertThat(manager.creationCount).isEqualTo(1);
  }

  @Test
  void getSessionRecreatesSessionWhenPreviousPageIsInactive() {
    when(session.isActive()).thenReturn(false);
    SofaScoreSessionImpl replacement = mock(SofaScoreSessionImpl.class);
    when(replacement.isActive()).thenReturn(true);
    manager.nextSession = replacement;

    manager.getSession();
    SofaScoreSession actual = manager.getSession();

    assertThat(actual).isSameAs(replacement);
    assertThat(manager.creationCount).isEqualTo(2);
  }

  private static final class TestSessionManager extends SofaScoreBrowserSessionManager {
    private final SofaScoreSessionImpl initialSession;
    private SofaScoreSessionImpl nextSession;
    private int creationCount;

    private TestSessionManager(
        SofaScoreProperties properties, SofaScoreSessionImpl initialSession) {
      super(properties);
      this.initialSession = initialSession;
    }

    @Override
    protected SofaScoreSessionImpl createManagedSession() {
      creationCount++;
      if (creationCount == 1) {
        return initialSession;
      }
      return nextSession;
    }
  }
}
