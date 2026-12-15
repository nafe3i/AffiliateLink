-- US4 : compteur de budget d'une campagne, une ligne par campagne.
-- Vit dans le module affiliate : la commission et le prélèvement se font dans la même transaction.
-- La ligne est créée à la première commission, à partir du budget de la campagne (OfferApi).
CREATE TABLE affiliate_campaign_budgets
(
    campaign_id     BIGINT PRIMARY KEY,

    total_amount    NUMERIC(14, 2)              NOT NULL,
    consumed_amount NUMERIC(14, 2)              NOT NULL DEFAULT 0,

    -- Date à laquelle le budget a été déclaré épuisé (événement BudgetExhausted publié une seule fois).
    exhausted_at    TIMESTAMP(6) WITH TIME ZONE,

    CONSTRAINT ck_affiliate_campaign_budgets_total
        CHECK (total_amount > 0),

    -- Dernier filet : le budget n'est jamais dépassé, même si le code se trompait.
    CONSTRAINT ck_affiliate_campaign_budgets_consumed
        CHECK (consumed_amount >= 0 AND consumed_amount <= total_amount)
);
