package io.breakmyprod.agent.application.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.breakmyprod.agent.application.port.out.Telemetry;
import io.breakmyprod.agent.domain.evidence.SystemHealth;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ShopStatusServiceTest {

    private static final SystemHealth HEALTH = new SystemHealth(true, Map.of("payments.queue.size", 0.0));

    private final Telemetry telemetry = mock(Telemetry.class);
    private final ShopStatusService shop = new ShopStatusService(telemetry);

    @Test
    void readsTheShopOnceForEveryVisitor() {
        when(telemetry.health()).thenReturn(HEALTH);
        assertThat(shop.latest()).isEmpty();

        shop.refresh();

        assertThat(shop.latest()).contains(HEALTH);
        assertThat(shop.latest()).contains(HEALTH);
        verify(telemetry, times(1)).health();
    }

    @Test
    void forgetsTheReadingWhenTheShopGoesDown() {
        when(telemetry.health()).thenReturn(HEALTH).thenThrow(new IllegalStateException("connection refused"));
        shop.refresh();

        shop.refresh();

        assertThat(shop.latest()).isEmpty();
    }
}
