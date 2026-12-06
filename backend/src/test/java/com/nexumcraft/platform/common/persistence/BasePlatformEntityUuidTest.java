package com.nexumcraft.platform.common.persistence;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class BasePlatformEntityUuidTest {

    @Test
    void assignsUuidBeforePersistenceWhenMissing() {
        TestEntity entity = new TestEntity();

        assertNull(entity.getId());
        entity.initializeForTest();

        UUID id = entity.getId();
        assertNotNull(id);
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getUpdatedAt());
    }

    private static final class TestEntity extends BasePlatformEntity {
        private TestEntity() {
            super("test-platform");
        }

        private void initializeForTest() {
            initializeTimestamps();
        }
    }
}
