-- US1 : chaque profil possede un mot de passe, stocke uniquement sous forme de hash (BCrypt).
-- VARCHAR(255) : un hash BCrypt fait 60 caracteres ; la marge permet un changement d'algorithme.
ALTER TABLE profile_profiles
    ADD COLUMN password_hash VARCHAR(255) NOT NULL;
