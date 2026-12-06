package com.nexumcraft.platform.common.persistence;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.UUID;

/**
 * 生成 RFC 9562 UUIDv7，并在同一生成器内保持时间顺序。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public final class UuidV7Generator {
    private static final long TIMESTAMP_MASK = 0x0000_FFFF_FFFF_FFFFL;
    private static final int MAX_SEQUENCE = 0x0FFF;
    private static final long RANDOM_MASK = 0x3FFF_FFFF_FFFF_FFFFL;
    private static final UuidV7Generator SYSTEM = new UuidV7Generator(Clock.systemUTC());

    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private long lastTimestamp = -1L;
    private int sequence = -1;

    public UuidV7Generator(Clock clock) {
        this.clock = clock;
    }

    /**
     * 生成下一个 UUIDv7。
     *
     * @return UUIDv7 标识
     */
    public synchronized UUID next() {
        long timestamp = Math.max(clock.millis(), lastTimestamp);
        if (timestamp == lastTimestamp) {
            if (sequence == MAX_SEQUENCE) {
                timestamp++;
                sequence = 0;
            } else {
                sequence++;
            }
        } else {
            sequence = 0;
        }
        lastTimestamp = timestamp;

        long mostSignificantBits = (timestamp & TIMESTAMP_MASK) << 16;
        mostSignificantBits |= 0x7000L;
        mostSignificantBits |= sequence;
        long leastSignificantBits = Long.MIN_VALUE | (random.nextLong() & RANDOM_MASK);
        return new UUID(mostSignificantBits, leastSignificantBits);
    }

    /**
     * 使用系统 UTC 时钟生成 UUIDv7。
     *
     * @return UUIDv7 标识
     */
    public static UUID nextUuid() {
        return SYSTEM.next();
    }

    /**
     * 读取 UUIDv7 中的 Unix 毫秒时间。
     *
     * @param id UUIDv7 标识
     * @return Unix 毫秒时间
     */
    public static long unixMillis(UUID id) {
        if (id == null || id.version() != 7) {
            throw new IllegalArgumentException("UUID must be version 7");
        }
        return (id.getMostSignificantBits() >>> 16) & TIMESTAMP_MASK;
    }
}
