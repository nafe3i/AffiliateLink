
package com.affiliatelink;

import com.affiliatelink.offre.service.OffreService;
import com.affiliatelink.offre.service.impl.OffreServiceImpl;

import java.lang.reflect.Constructor;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import com.affiliatelink.support.AbstractPostgresIT;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Inspection du bean OffreService dans le conteneur Spring (singleton, constructeur).
 * Renommé en *IT car il démarre Spring et une base (Testcontainers).
 */
@SpringBootTest
@ActiveProfiles("test")
class OffreServiceInspectionIT extends AbstractPostgresIT {

    @Autowired
    private ApplicationContext context;

    @Test
    void inspecterOffreService() {

        // 1. Accéder à l'infrastructure du conteneur
        assertInstanceOf(
                ConfigurableApplicationContext.class,
                context
        );

        ConfigurableApplicationContext configurable =
                (ConfigurableApplicationContext) context;

        var factory = configurable.getBeanFactory();

        // 2. Retrouver le nom du Bean
        String[] noms =
                context.getBeanNamesForType(OffreService.class);

        assertEquals(1, noms.length);

        String nom = noms[0];

        // 3. Inspecter la définition
        assertTrue(factory.containsBeanDefinition(nom));

        BeanDefinition definition =
                factory.getBeanDefinition(nom);

        System.out.println("Nom : " + nom);

        System.out.println(
                "Classe déclarée : "
                        + definition.getBeanClassName()
        );

        System.out.println(
                "Singleton : " + factory.isSingleton(nom)
        );

        System.out.println(
                "Déjà dans le cache singleton : "
                        + factory.containsSingleton(nom)
        );

        // 4. Inspecter les constructeurs Java
        for (Constructor<?> constructeur :
                OffreServiceImpl.class.getDeclaredConstructors()) {

            System.out.println(
                    "Constructeur : " + constructeur
            );

            for (Class<?> type :
                    constructeur.getParameterTypes()) {

                System.out.println(
                        "Dépendance déclarée : " + type.getName()
                );
            }
        }

        // 5. Demander le Bean deux fois
        Object premier = context.getBean(nom);
        Object second = context.getBean(nom);

        System.out.println(
                "Classe réelle : " + premier.getClass().getName()
        );

        System.out.println(
                "Même instance : " + (premier == second)
        );

        assertSame(premier, second);
    }

}
