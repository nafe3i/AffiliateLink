# ---------- Étape 1 : construire le JAR (Maven + JDK) ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Le pom seul d'abord : tant qu'il ne change pas, Docker réutilise
# les dépendances déjà téléchargées (cache de couche).
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Les tests ne tournent pas ici : c'est le rôle du pipeline Jenkins, avant cette étape.
COPY src ./src
RUN mvn -B clean package -DskipTests

# ---------- Étape 2 : exécuter le JAR (JRE seul) ----------
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Utilisateur dédié, sans droits root.
RUN addgroup -S spring && adduser -S spring -G spring
COPY --from=build --chown=spring:spring /build/target/*.jar app.jar
USER spring

EXPOSE 8080

# Readiness = application + base prêtes (brief 3, US4).
# start-period large : sur le VPS, le démarrage a pris jusqu'à 160 secondes.
HEALTHCHECK --interval=10s --timeout=5s --start-period=240s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/readiness || exit 1

# Java prend au plus 60 % de la mémoire du conteneur pour le heap.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]
