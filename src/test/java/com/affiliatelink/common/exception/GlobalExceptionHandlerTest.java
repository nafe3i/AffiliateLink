package com.affiliatelink.common.exception;

import com.affiliatelink.common.exception.offre.CampagneNotFoundException;
import com.affiliatelink.common.exception.offre.CampagneNotValidateException;
import com.affiliatelink.common.exception.offre.CampagneStatusConflictException;
import com.affiliatelink.common.exception.offre.OffreNotFoundException;
import com.affiliatelink.common.exception.offre.OffreNotValideException;
import com.affiliatelink.common.exception.profil.AdvertiserNotActiveException;
import com.affiliatelink.common.exception.offre.TagInvalideException;
import com.affiliatelink.common.exception.profil.EmailAlreadyExistsException;
import com.affiliatelink.common.exception.profil.EmailRequiredException;
import com.affiliatelink.common.exception.profil.ProfileNotFoundException;
import com.affiliatelink.common.exception.profil.ProfileStatusConflictException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vérifie la traduction de chaque exception métier en réponse HTTP :
 * le statut vient de sa catégorie (404 / 409 / 400), le code "error" de l'exception elle-même.
 *
 * <p>Passe par Spring MVC (MockMvc autonome) et non par un appel direct du handler :
 * c'est Spring qui choisit le handler le plus proche du type de l'exception,
 * et c'est ce choix qu'on veut vérifier.</p>
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;
    private ThrowingController controller;

    @BeforeEach
    void setUp() {
        controller = new ThrowingController();
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    static Stream<Arguments> businessExceptions() {
        return Stream.of(
                // Introuvable -> 404
                Arguments.of(sup(() -> new ProfileNotFoundException("x")), 404, "PROFILE_NOT_FOUND"),
                Arguments.of(sup(() -> new OffreNotFoundException("x")), 404, "OFFRE_NOT_FOUND"),
                Arguments.of(sup(() -> new CampagneNotFoundException("x")), 404, "CAMPAGNE_NOT_FOUND"),
                // Conflit avec l'état actuel -> 409
                Arguments.of(sup(() -> new EmailAlreadyExistsException("x")), 409, "EMAIL_ALREADY_EXISTS"),
                Arguments.of(sup(() -> new ProfileStatusConflictException("x")), 409, "PROFILE_STATUS_INVALID"),
                Arguments.of(sup(() -> new AdvertiserNotActiveException("x")), 409, "ADVERTISER_NOT_ACTIVE"),
                Arguments.of(sup(() -> new CampagneStatusConflictException("x")), 409, "CAMPAGNE_STATUS_CONFLICT"),
                // Donnée invalide -> 400
                Arguments.of(sup(() -> new EmailRequiredException("x")), 400, "EMAIL_REQUIRED"),
                Arguments.of(sup(() -> new OffreNotValideException("x")), 400, "OFFRE_INVALID"),
                Arguments.of(sup(() -> new TagInvalideException("x")), 400, "TAG_INVALID"),
                Arguments.of(sup(() -> new CampagneNotValidateException("x")), 400, "CAMPAGNE_INVALID")
        );
    }

    @ParameterizedTest(name = "{2} -> {1}")
    @MethodSource("businessExceptions")
    void traduitChaqueExceptionMetierEnProblemDetail(
            Supplier<RuntimeException> exception,
            int expectedStatus,
            String expectedError
    ) throws Exception {
        controller.toThrow = exception;

        mockMvc.perform(get("/throw"))
                .andExpect(status().is(expectedStatus))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.error").value(expectedError))
                .andExpect(jsonPath("$.detail").value("x"));
    }

    private static Supplier<RuntimeException> sup(Supplier<RuntimeException> supplier) {
        return supplier;
    }

    /** Contrôleur de test : lève l'exception demandée. */
    @RestController
    static class ThrowingController {

        Supplier<RuntimeException> toThrow;

        @GetMapping("/throw")
        void throwIt() {
            throw toThrow.get();
        }
    }
}
