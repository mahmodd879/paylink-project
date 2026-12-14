package com.paylink.paylink.settings;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(JpaSettingStore.class)
class JpaSettingStoreTest {

    @Autowired
    private JpaSettingStore store;

    @Autowired
    private EntityManager entityManager;

    @Test
    void seededFixedFeeIsReadFromTheDatabase() {
        assertEquals("2.50", store.find("fee.fixed.amount").orElseThrow());
    }

    @Test
    void unknownKeyReturnsEmpty() {
        assertTrue(store.find("no.such.key").isEmpty());
    }

    @Test
    void saveUpdatesAnExistingSetting() {
        store.save("fee.fixed.amount", "3.00");
        entityManager.flush();
        entityManager.clear();

        assertEquals("3.00", store.find("fee.fixed.amount").orElseThrow());
    }

    @Test
    void saveCreatesAMissingSetting() {
        store.save("test.new.key", "42");
        entityManager.flush();
        entityManager.clear();

        assertEquals("42", store.find("test.new.key").orElseThrow());
    }
}