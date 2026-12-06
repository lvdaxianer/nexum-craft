package com.nexumcraft.platform;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Stable UUID fixtures for tests that previously used numeric database IDs. */
public final class TestIds {
    private TestIds() {
    }

    public static UUID id(long value) {
        return UUID.nameUUIDFromBytes(("test-id-" + value).getBytes(StandardCharsets.UTF_8));
    }
}
