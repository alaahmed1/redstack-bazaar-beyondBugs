package com.redstack.bazaar.service.invoice;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for thread-safe, unique invoice numbering (F11). */
class InvoiceNumberGeneratorTest {

    @Test
    void producesExpectedFormat() {
        String number = new InvoiceNumberGenerator(0L).next();
        assertThat(number).matches("INV-\\d{4}-\\d{6}");
    }

    @Test
    void sequenceStartsAfterSeed() {
        InvoiceNumberGenerator generator = new InvoiceNumberGenerator(5L);
        assertThat(generator.next()).endsWith("-000006");
        assertThat(generator.next()).endsWith("-000007");
    }

    @Test
    void concurrentCallsNeverCollide() throws InterruptedException {
        int threads = 50;
        int perThread = 100;
        InvoiceNumberGenerator generator = new InvoiceNumberGenerator(0L);
        Set<String> seen = Collections.synchronizedSet(new HashSet<>());

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    for (int j = 0; j < perThread; j++) {
                        seen.add(generator.next());
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertThat(done.await(10, TimeUnit.SECONDS)).isTrue();
        pool.shutdownNow();

        // Every one of the 5000 generated numbers must be unique.
        assertThat(seen).hasSize(threads * perThread);
    }
}
