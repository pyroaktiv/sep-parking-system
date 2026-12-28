package rs.ftn.sep.psp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import rs.ftn.sep.security.auth.StaffAuthenticator;
import rs.ftn.sep.security.crypto.SecretCipher;

/** Lozinke (bcrypt), šifrovanje tajni u bazi (AES-256-GCM) i prijava osoblja uz MFA. */
@Configuration
public class CryptoConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecretCipher secretCipher(PspProperties props) {
        return new SecretCipher(props.secretsKey());
    }

    @Bean
    public StaffAuthenticator staffAuthenticator(PasswordEncoder passwordEncoder, SecretCipher cipher) {
        return new StaffAuthenticator(passwordEncoder, cipher);
    }
}
