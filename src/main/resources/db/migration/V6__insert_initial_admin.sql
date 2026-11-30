-- 1. Create the initial administrator in the parent table
INSERT INTO profile_profiles (email,
                              password_hash,
                              status,
                              created_at)
VALUES ('admin@affiliatelink.com',
        '$2a$10$2s6igLXXJjVZ2oIpAyot7eGGKGyNT8Bwm8dMqdfQVLMvbPtm0gyIS',
        'ACTIVE',
        CURRENT_TIMESTAMP);

-- 2. Create the corresponding record in the child table
INSERT INTO profile_admins (id)
SELECT id
FROM profile_profiles
WHERE email = 'admin@affiliatelink.com';
