package io.github.pgatzka.helios.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dwo.InfoSourceDWO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.properties.HeliosProperties;
import io.github.pgatzka.helios.properties.InfoSourceProperties;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InfoSourceSyncServiceTest {

    private final HeliosProperties properties = new HeliosProperties();

    @Mock
    private InfoSourceService infoSourceService;

    private InfoSourceSyncService service;

    @BeforeEach
    void setUp() {
        service = new InfoSourceSyncService(properties, infoSourceService);
    }

    @Test
    void doesNothingWithoutConfiguredOrExistingInfoSources() {
        when(infoSourceService.findAll()).thenReturn(List.of());

        service.sync();

        verify(infoSourceService, never()).upsert(any());
    }

    @Test
    void createsConfiguredActiveInfoSource() {
        configure("alpha", true);
        when(infoSourceService.findAll()).thenReturn(List.of());

        service.sync();

        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "alpha", true));
    }

    @Test
    void createsConfiguredInactiveInfoSourceAsInactive() {
        configure("gamma", false);
        when(infoSourceService.findAll()).thenReturn(List.of());

        service.sync();

        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "gamma", false));
    }

    @Test
    void createsEveryMissingInfoSource() {
        configure("alpha", true);
        configure("beta", true);
        configure("gamma", false);
        when(infoSourceService.findAll()).thenReturn(List.of());

        service.sync();

        verify(infoSourceService).findAll();
        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "alpha", true));
        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "beta", true));
        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "gamma", false));
        verifyNoMoreInteractions(infoSourceService);
    }

    @Test
    void leavesActiveInfoSourceThatIsStillConfiguredActive() {
        configure("alpha", true);
        when(infoSourceService.findAll()).thenReturn(List.of(existing(1, "alpha", true)));

        service.sync();

        verify(infoSourceService, never()).upsert(any());
    }

    @Test
    void leavesInactiveInfoSourceThatIsStillConfiguredInactive() {
        configure("gamma", false);
        when(infoSourceService.findAll()).thenReturn(List.of(existing(1, "gamma", false)));

        service.sync();

        verify(infoSourceService, never()).upsert(any());
    }

    @Test
    void activatesExistingInfoSourceThatBecameActive() {
        configure("alpha", true);
        InfoSourceDRO alpha = existing(1, "alpha", false);
        when(infoSourceService.findAll()).thenReturn(List.of(alpha));

        service.sync();

        verify(infoSourceService).upsert(new InfoSourceDWO(1L, alpha.key(), "alpha", true));
    }

    @Test
    void deactivatesExistingInfoSourceThatBecameInactive() {
        configure("alpha", false);
        InfoSourceDRO alpha = existing(1, "alpha", true);
        when(infoSourceService.findAll()).thenReturn(List.of(alpha));

        service.sync();

        verify(infoSourceService).upsert(new InfoSourceDWO(1L, alpha.key(), "alpha", false));
    }

    @Test
    void deactivatesActiveInfoSourceThatIsNoLongerConfigured() {
        InfoSourceDRO legacy = existing(1, "legacy", true);
        when(infoSourceService.findAll()).thenReturn(List.of(legacy));

        service.sync();

        verify(infoSourceService).upsert(new InfoSourceDWO(1L, legacy.key(), "legacy", false));
    }

    @Test
    void leavesInactiveInfoSourceThatIsNoLongerConfigured() {
        when(infoSourceService.findAll()).thenReturn(List.of(existing(1, "legacy", false)));

        service.sync();

        verify(infoSourceService, never()).upsert(any());
    }

    @Test
    void matchesInfoSourcesByExactName() {
        configure("Alpha", true);
        InfoSourceDRO lowerCase = existing(1, "alpha", true);
        when(infoSourceService.findAll()).thenReturn(List.of(lowerCase));

        service.sync();

        verify(infoSourceService).upsert(new InfoSourceDWO(1L, lowerCase.key(), "alpha", false));
        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "Alpha", true));
    }

    @Test
    void handlesCreationsSwitchesAndUnchangedInfoSourcesInOneRun() {
        configure("stays-active", true);
        configure("stays-inactive", false);
        configure("turns-active", true);
        configure("turns-inactive", false);
        configure("new-active", true);
        configure("new-inactive", false);
        InfoSourceDRO turnsActive = existing(3, "turns-active", false);
        InfoSourceDRO turnsInactive = existing(4, "turns-inactive", true);
        InfoSourceDRO removed = existing(5, "removed", true);
        when(infoSourceService.findAll())
                .thenReturn(List.of(
                        existing(1, "stays-active", true),
                        existing(2, "stays-inactive", false),
                        turnsActive,
                        turnsInactive,
                        removed));

        service.sync();

        verify(infoSourceService).findAll();
        verify(infoSourceService).upsert(new InfoSourceDWO(3L, turnsActive.key(), "turns-active", true));
        verify(infoSourceService).upsert(new InfoSourceDWO(4L, turnsInactive.key(), "turns-inactive", false));
        verify(infoSourceService).upsert(new InfoSourceDWO(5L, removed.key(), "removed", false));
        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "new-active", true));
        verify(infoSourceService).upsert(new InfoSourceDWO(null, null, "new-inactive", false));
        verifyNoMoreInteractions(infoSourceService);
    }

    private void configure(String name, boolean active) {
        properties.getInfoSources().put(name, new InfoSourceProperties(null, active, Duration.ofHours(1)));
    }

    private static InfoSourceDRO existing(long id, String name, boolean active) {
        return new InfoSourceDRO(id, UUID.randomUUID(), name, active);
    }
}
