package com.qintianhong.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

class AuditLogAspectTest {

    private static final class RecordingStore implements AuditStore {

        private final List<AuditEvent> events = new ArrayList<>();

        @Override
        public void save(List<AuditEvent> batch) {
            events.addAll(batch);
        }
    }

    public static class DemoService {

        @AuditLog(module = "order", action = "create", key = "#request.orderNo")
        public String create(OrderRequest request) {
            return "created:" + request.orderNo();
        }

        @AuditLog(module = "order", action = "cancel", key = "#orderNo")
        public void cancel(String orderNo) {
            throw new IllegalStateException("order already shipped");
        }
    }

    private record OrderRequest(String orderNo, String password) {
    }

    private RecordingStore store;
    private AuditDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        store = new RecordingStore();
        dispatcher = new AuditDispatcher(store, 100, 50, 5000);
        AuditMasker masker = new AuditMasker(List.of("password"));
        ObjectMapper mapper = new ObjectMapper();
        AuditArgumentFormatter formatter = values -> {
            try {
                return mapper.writeValueAsString(values);
            } catch (Exception exception) {
                return "[]";
            }
        };
        AuditLogAspect aspect = new AuditLogAspect(dispatcher, masker,
                () -> "u-1001", formatter);
        AspectJProxyFactory factory = new AspectJProxyFactory(new DemoService());
        factory.setProxyTargetClass(true);
        factory.addAspect(aspect);
    }

    @Test
    void recordsSuccessfulInvocationWithSpelKeyAndMaskedArgs() {
        RecordingStore recordingStore = new RecordingStore();
        AuditDispatcher localDispatcher = new AuditDispatcher(recordingStore, 100, 50, 5000);
        AuditLogAspect aspect = newAspect(localDispatcher);
        DemoService proxy = proxyOf(aspect);

        String result = proxy.create(new OrderRequest("ORD-1001", "p@ssw0rd"));
        localDispatcher.flush();

        assertThat(result).isEqualTo("created:ORD-1001");
        assertThat(recordingStore.events).hasSize(1);
        AuditEvent event = recordingStore.events.get(0);
        assertThat(event.module()).isEqualTo("order");
        assertThat(event.action()).isEqualTo("create");
        assertThat(event.bizKey()).isEqualTo("ORD-1001");
        assertThat(event.operator()).isEqualTo("u-1001");
        assertThat(event.success()).isTrue();
        assertThat(event.args()).doesNotContain("p@ssw0rd");
        assertThat(event.costMs()).isGreaterThanOrEqualTo(0);
    }

    @Test
    void recordsFailureAndRethrows() {
        RecordingStore recordingStore = new RecordingStore();
        AuditDispatcher localDispatcher = new AuditDispatcher(recordingStore, 100, 50, 5000);
        DemoService proxy = proxyOf(newAspect(localDispatcher));

        assertThatThrownBy(() -> proxy.cancel("ORD-1002"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already shipped");

        localDispatcher.flush();
        assertThat(recordingStore.events).hasSize(1);
        AuditEvent event = recordingStore.events.get(0);
        assertThat(event.success()).isFalse();
        assertThat(event.error()).contains("IllegalStateException");
        assertThat(event.bizKey()).isEqualTo("ORD-1002");
    }

    @Test
    void dropsEventsWhenQueueIsFullInsteadOfBlocking() {
        RecordingStore recordingStore = new RecordingStore();
        AuditDispatcher tiny = new AuditDispatcher(recordingStore, 1, 1, 60000);
        AuditLogAspect aspect = newAspect(tiny);
        DemoService proxy = proxyOf(aspect);

        proxy.create(new OrderRequest("A-1", "x"));
        proxy.create(new OrderRequest("A-2", "x"));

        assertThat(tiny.droppedCount()).isGreaterThanOrEqualTo(1);
    }

    private AuditLogAspect newAspect(AuditDispatcher target) {
        ObjectMapper mapper = new ObjectMapper();
        return new AuditLogAspect(target, new AuditMasker(List.of("password")), () -> "u-1001",
                values -> {
                    try {
                        return mapper.writeValueAsString(values);
                    } catch (Exception exception) {
                        return "[]";
                    }
                });
    }

    private DemoService proxyOf(AuditLogAspect aspect) {
        AspectJProxyFactory factory = new AspectJProxyFactory(new DemoService());
        factory.setProxyTargetClass(true);
        factory.addAspect(aspect);
        return factory.getProxy();
    }
}
