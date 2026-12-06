package com.nexumcraft.platform.delivery.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.delivery.domain.DeliveryIdempotencyRecord;
import com.nexumcraft.platform.delivery.repository.DeliveryIdempotencyRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 提供跨重启可恢复的交付写操作幂等索引。 */
@Service
public class DeliveryIdempotencyService {
    private static final Logger LOG = LoggerFactory.getLogger(DeliveryIdempotencyService.class);
    private final DeliveryIdempotencyRepository repository;
    private final DeliveryAuditService auditService;

    public DeliveryIdempotencyService(
            DeliveryIdempotencyRepository repository, DeliveryAuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public Optional<UUID> findExisting(
            AuthenticatedUser actor, String operation, String key, String... values) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        String normalizedKey = key.trim();
        validateKey(normalizedKey);
        String fingerprint = fingerprint(operation, values);
        return repository.findByPlatformIdAndOperationAndIdempotencyKey(
                        actor.platformId(), operation, normalizedKey)
                .map(record -> replay(actor, record, fingerprint));
    }

    public void remember(
            AuthenticatedUser actor, String operation, String key, UUID roundId, String... values) {
        if (key == null || key.isBlank()) {
            return;
        }
        String normalizedKey = key.trim();
        validateKey(normalizedKey);
        repository.save(new DeliveryIdempotencyRecord(
                actor.platformId(), operation, normalizedKey, fingerprint(operation, values), roundId));
    }

    private UUID replay(
            AuthenticatedUser actor, DeliveryIdempotencyRecord record, String fingerprint) {
        if (!record.getRequestFingerprint().equals(fingerprint)) {
            throw new DeliveryException(ApiErrorCode.IDEMPOTENCY_CONFLICT,
                    Map.of("operation", record.getOperation()));
        }
        LOG.info("delivery idempotency replay operation={} platformId={} roundId={}",
                record.getOperation(), actor.platformId(), record.getRoundId());
        auditService.record(actor, "DELIVERY_IDEMPOTENCY_REPLAY",
                String.valueOf(record.getRoundId()), "operation=" + record.getOperation());
        return record.getRoundId();
    }

    private void validateKey(String key) {
        if (key.length() > 128) {
            throw new DeliveryException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("Idempotency-Key", "长度不能超过 128 个字符"));
        }
    }

    private String fingerprint(String operation, String... values) {
        String payload = operation + "\u001f" + String.join("\u001f", values);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required", exception);
        }
    }
}
