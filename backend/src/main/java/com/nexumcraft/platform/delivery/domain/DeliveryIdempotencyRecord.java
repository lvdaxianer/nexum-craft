package com.nexumcraft.platform.delivery.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** 交付写操作的持久化幂等索引。 */
@Entity
@Table(name = "delivery_idempotency_records")
public class DeliveryIdempotencyRecord extends BasePlatformEntity {
    @Column(nullable = false, length = 64)
    private String operation;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 128)
    private String requestFingerprint;

    @Column(name = "round_id", nullable = false)
    private UUID roundId;

    protected DeliveryIdempotencyRecord() {
    }

    public DeliveryIdempotencyRecord(
            String platformId, String operation, String idempotencyKey,
            String requestFingerprint, UUID roundId) {
        super(platformId);
        this.operation = operation;
        this.idempotencyKey = idempotencyKey;
        this.requestFingerprint = requestFingerprint;
        this.roundId = roundId;
    }

    public String getOperation() { return operation; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestFingerprint() { return requestFingerprint; }
    public UUID getRoundId() { return roundId; }
}
