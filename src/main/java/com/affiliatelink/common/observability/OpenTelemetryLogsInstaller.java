package com.affiliatelink.common.observability;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Brief 3, US6 : envoie aussi les logs à OpenTelemetry (OTLP -> Loki), en plus de la console.
 *
 * <p>Logback reste configuré par Spring Boot (console texte en dev, JSON ECS en prod, fichier en dev) :
 * on AJOUTE un appender au logger racine au lieu de réécrire toute la configuration dans un
 * logback-spring.xml. Ce que US3 a mis en place ne change pas.</p>
 *
 * <p>Le SDK OpenTelemetry (bean {@link OpenTelemetry} créé par Spring Boot) relie chaque log
 * à la trace en cours : dans Grafana, on passe d'un log à sa trace en un clic.</p>
 *
 * <p>Limite : les tout premiers logs du démarrage (avant la création de ce bean) restent
 * seulement sur la console.</p>
 */
@Component
@ConditionalOnProperty(name = "management.logging.export.otlp.enabled", havingValue = "true", matchIfMissing = true)
public class OpenTelemetryLogsInstaller implements InitializingBean, DisposableBean {

    private static final String APPENDER_NAME = "OTEL";

    private final OpenTelemetry openTelemetry;
    private OpenTelemetryAppender appender;

    public OpenTelemetryLogsInstaller(OpenTelemetry openTelemetry) {
        this.openTelemetry = openTelemetry;
    }

    @Override
    public void afterPropertiesSet() {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();

        appender = new OpenTelemetryAppender();
        appender.setContext(context);
        appender.setName(APPENDER_NAME);
        appender.setOpenTelemetry(openTelemetry);
        // Nom du thread, etc. : utile pour comprendre un log, sans donnée personnelle.
        appender.setCaptureExperimentalAttributes(true);
        appender.start();

        context.getLogger(Logger.ROOT_LOGGER_NAME).addAppender(appender);
    }

    @Override
    public void destroy() {
        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        context.getLogger(Logger.ROOT_LOGGER_NAME).detachAppender(APPENDER_NAME);
        appender.stop();
    }
}
