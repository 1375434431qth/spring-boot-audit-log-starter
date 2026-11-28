package com.qintianhong.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decouples business threads from persistence: {@code offer()} is non-blocking, a single
 * daemon worker drains the queue in batches. When the queue is full events are dropped and
 * counted, so an audit backlog can never stall the business path.
 */
public class AuditDispatcher implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AuditDispatcher.class);

    private final AuditStore store;
    private final int batchSize;
    private final long flushIntervalMs;
    private final BlockingQueue<AuditEvent> queue;
    private final AtomicLong dropped = new AtomicLong();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "audit-dispatcher");
        thread.setDaemon(true);
        return thread;
    });
    private volatile boolean running = true;

    public AuditDispatcher(AuditStore store, int queueCapacity, int batchSize, long flushIntervalMs) {
        this.store = store;
        this.batchSize = Math.max(1, batchSize);
        this.flushIntervalMs = Math.max(1, flushIntervalMs);
        this.queue = new ArrayBlockingQueue<>(Math.max(1, queueCapacity));
    }

    @PostConstruct
    public void start() {
        worker.submit(this::loop);
        log.info("audit dispatcher started, queue capacity {}", queue.remainingCapacity());
    }

    /** Non blocking. Returns false when the event was dropped. */
    public boolean offer(AuditEvent event) {
        if (!running) {
            return false;
        }
        if (queue.offer(event)) {
            return true;
        }
        long total = dropped.incrementAndGet();
        if (total == 1 || total % 1000 == 0) {
            log.warn("audit queue full, {} events dropped so far", total);
        }
        return false;
    }

    /** Drains the queue synchronously; useful for tests and graceful shutdown. */
    public void flush() {
        List<AuditEvent> batch = new ArrayList<>();
        queue.drainTo(batch);
        persist(batch);
    }

    public long droppedCount() {
        return dropped.get();
    }

    private void loop() {
        List<AuditEvent> batch = new ArrayList<>(batchSize);
        while (running) {
            try {
                AuditEvent first = queue.poll(flushIntervalMs, TimeUnit.MILLISECONDS);
                if (first == null) {
                    continue;
                }
                batch.add(first);
                queue.drainTo(batch, batchSize - 1);
                persist(batch);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception exception) {
                log.warn("audit batch failed", exception);
                batch.clear();
            }
        }
    }

    private void persist(List<AuditEvent> batch) {
        if (batch.isEmpty()) {
            return;
        }
        try {
            store.save(batch);
        } catch (Exception exception) {
            log.warn("audit store failed, {} events lost", batch.size(), exception);
        } finally {
            batch.clear();
        }
    }

    @Override
    @PreDestroy
    public void close() {
        running = false;
        worker.shutdown();
        try {
            worker.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        flush();
    }
}
