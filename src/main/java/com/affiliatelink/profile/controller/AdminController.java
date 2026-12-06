package com.affiliatelink.profile.controller;


import com.affiliatelink.profile.dto.ProfileDTO;
import com.affiliatelink.profile.service.ProfileService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Moderation des comptes par l'administrateur.
 *
 * <p>PATCH et non GET : ces requetes modifient l'etat du profil. Un GET doit rester
 * "safe" (RFC 9110) : un navigateur, un proxy ou un robot peut le rejouer ou le
 * precharger sans intention de l'utilisateur.</p>
 */
@RestController
@RequestMapping("/api/admin/profiles/{id}")
public class AdminController {

    private final ProfileService profileService;

    public AdminController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @PatchMapping("/activate")
    public ResponseEntity<ProfileDTO> activate(@PathVariable("id") Long idProfile) {
        return ResponseEntity.ok(profileService.activateProfile(idProfile));
    }

    @PatchMapping("/suspend")
    public ResponseEntity<ProfileDTO> suspend(@PathVariable("id") Long idProfile) {
        return ResponseEntity.ok(profileService.suspendProfile(idProfile));
    }
}
