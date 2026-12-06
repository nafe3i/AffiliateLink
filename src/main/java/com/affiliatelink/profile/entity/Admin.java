package com.affiliatelink.profile.entity;

import com.affiliatelink.profile.ProfileRole;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

/**
 * Administrateur de la plateforme. Pas d'inscription publique :
 * il est créé au démarrage à partir de variables d'environnement (AdminInitializer).
 */
@Entity
@Table(name = "profile_admins")
@PrimaryKeyJoinColumn(name = "id")
public class Admin extends Profile {

    protected Admin() {
    }

    public Admin(String email, String passwordHash) {
        super(email, passwordHash);
    }

    @Override
    public ProfileRole getRole() {
        return ProfileRole.ADMIN;
    }
}
