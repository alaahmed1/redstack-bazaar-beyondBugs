package com.redstack.bazaar;

import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.service.AdminUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Two administrators demoting each other at the same time must not leave the
 * system without an administrator.
 *
 * <p>The test commits real rows, so it runs only against a database that has no
 * administrator yet, and removes the two it creates.</p>
 */
@SpringBootTest
class LastAdminConcurrencyTest {

    @Autowired
    private AdminUserService adminUserService;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private PlatformTransactionManager txManager;

    private final List<UUID> created = new ArrayList<>();

    @AfterEach
    void removeCreatedAccounts() {
        appUserRepository.deleteAllById(created);
    }

    private UUID createAdmin() {
        UUID id = appUserRepository.saveAndFlush(new AppUser(
                "race-admin-" + UUID.randomUUID() + "@test.local", "unused-hash", Role.ADMIN)).getId();
        created.add(id);
        return id;
    }

    private long adminCount() {
        return appUserRepository.findAll().stream()
                .filter(user -> user.getRole() == Role.ADMIN)
                .count();
    }

    @Test
    void concurrentDemotionsLeaveOneAdministrator() throws Exception {
        assumeTrue(adminCount() == 0, "needs a database without administrators");
        UUID first = createAdmin();
        UUID second = createAdmin();

        TransactionTemplate tx = new TransactionTemplate(txManager);
        CountDownLatch firstHasDemoted = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            // Demotes one admin, then holds its transaction open for a moment.
            Future<?> a = pool.submit(() -> tx.executeWithoutResult(status -> {
                adminUserService.updateUserRole(first, Role.CUSTOMER);
                firstHasDemoted.countDown();
                pause();
            }));
            // Tries to demote the other while the first change is uncommitted.
            Future<?> b = pool.submit(() -> {
                await(firstHasDemoted);
                adminUserService.updateUserRole(second, Role.CUSTOMER);
            });

            a.get(30, TimeUnit.SECONDS);
            assertThatThrownBy(() -> b.get(30, TimeUnit.SECONDS))
                    .isInstanceOf(ExecutionException.class)
                    .cause()
                    .isInstanceOfSatisfying(ResponseStatusException.class, e ->
                            assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        } finally {
            pool.shutdownNow();
        }

        assertThat(adminCount()).isEqualTo(1);
    }

    private static void pause() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the first demotion never happened");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
