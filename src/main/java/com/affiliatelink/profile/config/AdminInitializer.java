package com.affiliatelink.profile.config;

import com.affiliatelink.profile.entity.Admin;
import com.affiliatelink.profile.repository.AdminRepository;
import com.affiliatelink.profile.repository.ProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Crée le compte administrateur au démarrage, à partir de ADMIN_EMAIL et ADMIN_PASSWORD.
 * Aucun secret dans le dépôt ; si les variables sont absentes, aucun admin n'est créé.
 * Idempotent : ne fait rien si l'admin existe déjà ; refuse un e-mail pris par un autre profil. Ne logge jamais l'e-mail (loi 09-08).
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final ProfileRepository profileRepository;
    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminInitializer(
            ProfileRepository profileRepository,
            AdminRepository adminRepository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_EMAIL:}") String adminEmail,
            @Value("${ADMIN_PASSWORD:}") String adminPassword
    ) {
        this.profileRepository = profileRepository;
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            log.warn("ADMIN_EMAIL or ADMIN_PASSWORD not set: no admin account created");
            return;
        }
        if (adminRepository.existsByEmail(adminEmail)) {
            log.debug("Admin account already present");
            return;
        }
        // L'e-mail est déjà pris par un advertiser ou un publisher : on ne le promeut pas
        // en admin (élévation de privilèges) et on signale la mauvaise configuration.
        if (profileRepository.existsByEmail(adminEmail)) {
            log.warn("ADMIN_EMAIL is already used by a non-admin profile: no admin account created");
            return;
        }
        Admin admin = new Admin(adminEmail, passwordEncoder.encode(adminPassword));
        admin.activate(); // un admin n'attend pas de validation : PENDING -> ACTIVE
        Admin saved = adminRepository.save(admin);
        log.info("Admin account created adminId={}", saved.getId());
    }
}
