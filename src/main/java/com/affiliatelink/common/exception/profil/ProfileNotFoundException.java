package com.affiliatelink.common.exception.profil;

import com.affiliatelink.common.exception.ResourceNotFoundException;

/**
 * Profil introuvable (404).
 */
public class ProfileNotFoundException extends ResourceNotFoundException {

    public ProfileNotFoundException(String message) {
        super("PROFILE_NOT_FOUND", message);
    }
}
