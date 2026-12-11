package com.ndzela.admin.auth.application;

import com.ndzela.admin.auth.application.model.TokenRotation;
import com.ndzela.admin.common.exception.SessionExpiredException;
import com.ndzela.admin.config.properties.AppProperties;
import com.ndzela.admin.security.OpaqueTokens;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    private static final String TOKEN_PREFIX = "auth:rt:";
    private static final String USER_INDEX_PREFIX = "auth:rt-user:";
    private static final String GRACE_PREFIX = "auth:rt-grace:";
    private static final String GRACE_INDEX_PREFIX = "auth:rt-grace-user:";
    // Remembers the refresh tokens a driver's newer sign-in ended, so the app can tell "signed in elsewhere" from "expired".
    private static final String REPLACED_PREFIX = "auth:rt-replaced:";
    private static final String DRIVER_SUBJECT_PREFIX = "driver:";
    // A refresh token is single use, but its answer can be lost (a dropped connection, the app killed) or two requests can
    // carry it at once: for this long after its rotation it can still be exchanged, so the session is not lost to a race.
    private static final Duration REUSE_GRACE = Duration.ofSeconds(30);
    // Separates subject and session-id in the stored value; never appears in an email or a driver subject (UUIDs/colons).
    private static final String SEPARATOR = "\u0001";

    private final StringRedisTemplate redis;
    private final AppProperties props;

    // sessionId is carried through every rotation so a refresh can be checked, at the caller's discretion,
    // against the account's *current* session id: a token issued for a session that was since replaced
    // must not be able to revive it (see ADR-0022).
    public String issue(String subject, String sessionId) {
        String token = OpaqueTokens.generate();
        String hash = OpaqueTokens.hash(token);
        Duration ttl = ttlOf(subject);
        redis.opsForValue().set(TOKEN_PREFIX + hash, encode(subject, sessionId), ttl);
        redis.opsForSet().add(USER_INDEX_PREFIX + subject, hash);
        redis.expire(USER_INDEX_PREFIX + subject, ttl);
        return token;
    }

    public TokenRotation rotate(String token) {
        String hash = OpaqueTokens.hash(token);
        String stored = redis.opsForValue().getAndDelete(TOKEN_PREFIX + hash);
        boolean fromGrace = stored == null;
        if (fromGrace) {
            stored = redis.opsForValue().get(GRACE_PREFIX + hash);
        }
        if (stored == null) {
            if (Boolean.TRUE.equals(redis.hasKey(REPLACED_PREFIX + hash))) {
                log.info("Refresh refused: the session was ended by a newer sign-in");
                throw new SessionExpiredException("This session was ended by a newer sign-in.", SessionExpiredException.REPLACED);
            }
            log.info("Refresh refused: the token is unknown (expired, already used, revoked, or lost from Redis)");
            throw new SessionExpiredException("Invalid or expired session.");
        }
        String subject = subjectOf(stored);
        String sessionId = sessionIdOf(stored);
        redis.opsForSet().remove(USER_INDEX_PREFIX + subject, hash);
        if (!fromGrace) {
            keepForGrace(hash, stored, subject);
        }
        return new TokenRotation(subject, sessionId, issue(subject, sessionId));
    }

    // Returns the subject the revoked token belonged to, or null for an unknown/already-expired token.
    public String revoke(String token) {
        String hash = OpaqueTokens.hash(token);
        String stored = redis.opsForValue().getAndDelete(TOKEN_PREFIX + hash);
        String subject = null;
        if (stored != null) {
            subject = subjectOf(stored);
            redis.opsForSet().remove(USER_INDEX_PREFIX + subject, hash);
            forgetGrace(subject);
        }
        redis.delete(GRACE_PREFIX + hash);
        return subject;
    }

    public boolean hasActiveSession(String subject) {
        return Boolean.TRUE.equals(redis.hasKey(USER_INDEX_PREFIX + subject));
    }

    public void revokeAll(String subject) {
        var hashes = redis.opsForSet().members(USER_INDEX_PREFIX + subject);
        if (hashes != null) {
            boolean driver = subject.startsWith(DRIVER_SUBJECT_PREFIX);
            hashes.forEach(hash -> {
                redis.delete(TOKEN_PREFIX + hash);
                if (driver) {
                    redis.opsForValue().set(REPLACED_PREFIX + hash, "1", ttlOf(subject));
                }
            });
        }
        redis.delete(USER_INDEX_PREFIX + subject);
        forgetGrace(subject);
    }

    private Duration ttlOf(String subject) {
        return subject.startsWith(DRIVER_SUBJECT_PREFIX) ? props.auth().driverRefreshTokenTtl() : props.auth().refreshTokenTtl();
    }

    private void keepForGrace(String hash, String stored, String subject) {
        redis.opsForValue().set(GRACE_PREFIX + hash, stored, REUSE_GRACE);
        redis.opsForSet().add(GRACE_INDEX_PREFIX + subject, hash);
        redis.expire(GRACE_INDEX_PREFIX + subject, REUSE_GRACE);
    }

    private void forgetGrace(String subject) {
        var hashes = redis.opsForSet().members(GRACE_INDEX_PREFIX + subject);
        if (hashes != null) {
            hashes.forEach(hash -> redis.delete(GRACE_PREFIX + hash));
        }
        redis.delete(GRACE_INDEX_PREFIX + subject);
    }

    private static String encode(String subject, String sessionId) {
        return subject + SEPARATOR + (sessionId == null ? "" : sessionId);
    }

    private static String subjectOf(String stored) {
        return stored.substring(0, stored.indexOf(SEPARATOR));
    }

    private static String sessionIdOf(String stored) {
        String sessionId = stored.substring(stored.indexOf(SEPARATOR) + 1);
        return sessionId.isEmpty() ? null : sessionId;
    }
}
