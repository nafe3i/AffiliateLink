package com.affiliatelink.profile.repository;

import com.affiliatelink.profile.entity.Admin;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminRepository extends JpaRepository<Admin, Long> {

    /** Requête dérivée limitée aux admins (l'héritage JPA filtre sur le type Admin). */
    boolean existsByEmail(String email);
}
