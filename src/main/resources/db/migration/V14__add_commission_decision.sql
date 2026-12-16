-- US5 : décision de l'advertiser sur une commission (validation ou refus motivé).
ALTER TABLE affiliate_commissions
    ADD COLUMN rejection_reason VARCHAR(500),
    ADD COLUMN decided_at       TIMESTAMP(6) WITH TIME ZONE;

-- Un motif seulement pour un refus, et toujours pour un refus.
ALTER TABLE affiliate_commissions
    ADD CONSTRAINT ck_affiliate_commissions_rejection_reason
        CHECK ((status = 'REJECTED') = (rejection_reason IS NOT NULL));

-- Une date de décision seulement une fois la commission décidée.
ALTER TABLE affiliate_commissions
    ADD CONSTRAINT ck_affiliate_commissions_decided_at
        CHECK ((status = 'PENDING') = (decided_at IS NULL));
