
package com.affiliatelink.profile.service;

import com.affiliatelink.common.exception.profil.EmailAlreadyExistsException;
import com.affiliatelink.profile.dto.adminDto.AdminResponseDTO;
import com.affiliatelink.profile.dto.adminDto.CreateAdminRequestDTO;
import com.affiliatelink.profile.entity.Admin;
import com.affiliatelink.profile.mapper.AdminMapper;
import com.affiliatelink.profile.repository.AdminRepository;
import com.affiliatelink.profile.repository.ProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class AdminService {

    private static final Logger log =
            LoggerFactory.getLogger(AdminService.class);

    private final AdminRepository adminRepository;
    private final ProfileRepository profileRepository;
    private final AdminMapper adminMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminService(
            AdminRepository adminRepository,
            ProfileRepository profileRepository,
            AdminMapper adminMapper,
            PasswordEncoder passwordEncoder
    ) {
        this.adminRepository = adminRepository;
        this.profileRepository = profileRepository;
        this.adminMapper = adminMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AdminResponseDTO createAdmin(CreateAdminRequestDTO request) {

        log.debug("Admin creation requested");

        if (profileRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(
                    "Email already exists."
            );
        }

        String passwordHash =
                passwordEncoder.encode(request.password());

        Admin admin = new Admin(
                request.email(),
                passwordHash
        );

        Admin savedAdmin = adminRepository.save(admin);

        AdminResponseDTO response =
                adminMapper.toResponse(savedAdmin);

        Long adminId = savedAdmin.getId();

        logAfterCommit(() ->
                log.info(
                        "Admin created adminId={} status={}",
                        adminId,
                        savedAdmin.getStatus()
                )
        );

        return response;
    }

    private void logAfterCommit(Runnable action) {

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {
                        action.run();
                    }
                }
        );
    }
}
