ALTER TABLE mc.players
    ADD COLUMN oidc_issuer TEXT,
    ADD COLUMN oidc_subject TEXT,
    ADD CONSTRAINT uq_player_identity UNIQUE (oidc_issuer, oidc_subject),
    ADD CONSTRAINT complete_player_identity CHECK ((oidc_issuer IS NULL) = (oidc_subject IS NULL)),
    ALTER COLUMN email DROP NOT NULL;
