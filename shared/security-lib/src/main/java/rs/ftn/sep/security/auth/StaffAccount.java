package rs.ftn.sep.security.auth;

import java.time.Instant;

/** Podaci naloga osoblja potrebni za MFA i zaključavanje; implementira ih JPA entitet korisnika. */
public interface StaffAccount {

    String getPasswordHash();

    byte[] getMfaSecretEnc();

    void setMfaSecretEnc(byte[] mfaSecretEnc);

    boolean isMfaEnabled();

    void setMfaEnabled(boolean mfaEnabled);

    Long getLastTotpStep();

    void setLastTotpStep(Long lastTotpStep);

    int getFailedLoginCount();

    void setFailedLoginCount(int failedLoginCount);

    Instant getLockedUntil();

    void setLockedUntil(Instant lockedUntil);
}
