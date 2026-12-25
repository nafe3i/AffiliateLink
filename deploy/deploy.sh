#!/usr/bin/env bash
# Usage : ./deploy.sh VERSION
# Déploie une version ; si elle ne devient pas healthy, remet l'ancienne.
set -euo pipefail
cd "$(dirname "$0")"

NOUVELLE="$1"
ANCIENNE="$(grep '^APP_TAG=' .env | cut -d= -f2)"

lancer() {
  sed -i "s|^APP_TAG=.*|APP_TAG=$1|" .env
  docker compose pull --quiet app &&
  docker compose up -d --no-build --wait --wait-timeout 360
}

echo "Déploiement : $ANCIENNE -> $NOUVELLE"
if lancer "$NOUVELLE"; then
  echo "OK : version $NOUVELLE en ligne"
else
  echo "ECHEC : retour à la version $ANCIENNE"
  lancer "$ANCIENNE"
  exit 1
fi