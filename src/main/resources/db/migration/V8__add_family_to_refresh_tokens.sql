-- US4 : rotation des refresh tokens.
-- Une "famille" = la chaine de tokens issue d'une meme connexion (login -> refresh -> refresh...).
-- Si un token deja utilise est presente une 2e fois (vol probable), on revoque toute sa famille,
-- c'est-a-dire cette session seulement : les autres appareils de l'utilisateur ne sont pas touches.
--
-- Table deja remplie possible : ajout en 3 temps (expand), sinon NOT NULL echouerait
-- sur les lignes existantes.
ALTER TABLE security_refresh_tokens ADD COLUMN family_id UUID;

UPDATE security_refresh_tokens SET family_id = gen_random_uuid() WHERE family_id IS NULL;

ALTER TABLE security_refresh_tokens ALTER COLUMN family_id SET NOT NULL;

CREATE INDEX idx_security_refresh_tokens_family_id ON security_refresh_tokens (family_id);
