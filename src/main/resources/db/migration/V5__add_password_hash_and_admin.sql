ALTER TABLE profile_profiles
    ADD COLUMN password_hash VARCHAR(255) NOT NULL;

CREATE TABLE profile_admins
(
    id BIGINT PRIMARY KEY,

    CONSTRAINT fk_profile_admins_profile
        FOREIGN KEY (id)
            REFERENCES profile_profiles (id)
);