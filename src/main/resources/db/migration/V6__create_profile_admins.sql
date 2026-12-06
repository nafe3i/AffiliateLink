-- US2 : role ADMIN. Meme strategie d'heritage JOINED que advertisers et publishers :
-- les colonnes communes (email, password_hash, status) restent dans profile_profiles.
-- Aucun admin insere ici : pas de hash ni d'e-mail dans le depot (cree au demarrage).
CREATE TABLE profile_admins
(
    id BIGINT PRIMARY KEY,

    CONSTRAINT fk_profile_admins_profile
        FOREIGN KEY (id)
            REFERENCES profile_profiles (id)
);
