package com.urlshortener.link.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.link.AbstractIntegrationTest;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class IdGeneratorTest extends AbstractIntegrationTest {

    @Autowired
    IdGenerator idGenerator;

    @Test
    void eachIdIsBiggerThanThePreviousOne() {
        long first = idGenerator.nextId();
        long second = idGenerator.nextId();

        assertThat(second).isGreaterThan(first);
    }

    @Test
    void idsAreUniqueWhenCalledFromManyThreads() throws InterruptedException {
        Set<Long> ids = java.util.concurrent.ConcurrentHashMap.newKeySet();
        Runnable task = () -> {
            for (int i = 0; i < 50; i++) {
                ids.add(idGenerator.nextId());
            }
        };

        Thread[] threads = new Thread[8];
        for (int i = 0; i < threads.length; i++) {
            threads[i] = new Thread(task);
            threads[i].start();
        }
        for (Thread thread : threads) {
            thread.join();
        }

        assertThat(ids).hasSize(8 * 50);
    }
}
