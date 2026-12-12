package com.muster.mieterstrom.auth.internal;

import com.muster.mieterstrom.auth.persistence.RefreshTokenRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenTxService {

    private final RefreshTokenRepository refreshTokenRepository;

    public RefreshTokenTxService(RefreshTokenRepository refreshTokenRepository) {
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeFamily(UUID familyId, Instant revokedAt) {
        refreshTokenRepository.revokeFamily(familyId, revokedAt);
    }
}
