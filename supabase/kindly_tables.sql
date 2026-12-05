--------------------------------------------------------------------------------
-- KINDLY APP - SUPABASE DDL SCHEMA & SECURITY MIGRATION SCRIPT
--------------------------------------------------------------------------------
-- TEAM DECISIONS RECORDED:
-- 1. donor_display_name (VARCHAR(100) NULL) added to DONATIONS to support
--    FR 2.1.2 anonymous donations (flagged schema addition).
-- 2. FUNDRAISING_PROGRESS table: CONFIRMED from prototype logs that the live
--    table uses `raised_amount` (float8 default 0). We do NOT recreate or alter
--    "FundraisingProgress". Data dictionary section 3.1.7 is aligned to it.
--------------------------------------------------------------------------------
-- SECURITY NOTES:
-- - The app currently connects to Supabase with a service-role secret
--   (the sb_secret_... key read from local.properties), which BYPASSES RLS entirely.
-- - The RLS policies below are correct and future-proof for when the team switches
--   the app to the anon/publishable key. Until then, EVERY repository query MUST
--   filter explicitly by the current user (user_id / donor_id), because code-level
--   scoping is the only privacy enforcement.
-- - Recommendation: Rotate the service key (it was shared in a group chat) and
--   distribute secrets exclusively via local.properties.
--------------------------------------------------------------------------------

-- Enable pgcrypto if not already enabled (for gen_random_uuid())
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

--------------------------------------------------------------------------------
-- 1. PROPOSALS TABLE
--------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS PROPOSALS (
    proposal_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id TEXT NOT NULL,
    ngo_id TEXT NOT NULL,
    title VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    document_url TEXT NULL,
    status TEXT NOT NULL DEFAULT 'draft',
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now(),
    sent_at TIMESTAMPTZ NULL,
    CONSTRAINT chk_proposal_status CHECK (status IN ('draft', 'sent', 'approved', 'rejected'))
);

CREATE INDEX IF NOT EXISTS idx_proposals_user_id ON PROPOSALS(user_id);

--------------------------------------------------------------------------------
-- 2. DONATIONS TABLE
--------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS DONATIONS (
    donation_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    donor_id TEXT NOT NULL,
    ngo_id TEXT NOT NULL,
    amount NUMERIC(10,2) NOT NULL,
    personal_message TEXT NULL,
    payment_method TEXT NOT NULL,
    donor_display_name VARCHAR(100) NULL, -- Added to support anonymous / custom display name (FR 2.1.2)
    status TEXT NOT NULL DEFAULT 'pending',
    platform_fee NUMERIC(10,2) NULL,
    ngo_share NUMERIC(10,2) NULL,
    expires_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now(),
    CONSTRAINT chk_donation_status CHECK (status IN ('pending', 'confirmed', 'failed', 'retracted', 'expired', 'refunded', 'voided'))
);

CREATE INDEX IF NOT EXISTS idx_donations_donor_id ON DONATIONS(donor_id);
CREATE INDEX IF NOT EXISTS idx_donations_ngo_id ON DONATIONS(ngo_id);

--------------------------------------------------------------------------------
-- 3. PAYMENT_TRANSACTIONS TABLE
--------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS PAYMENT_TRANSACTIONS (
    payment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    donation_id UUID NOT NULL UNIQUE,
    gateway_reference TEXT NOT NULL UNIQUE,
    amount NUMERIC(10,2) NOT NULL,
    gateway_fee NUMERIC(10,2) NOT NULL,
    payment_status TEXT NOT NULL,
    processed_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ DEFAULT now(),
    CONSTRAINT fk_payment_donation FOREIGN KEY (donation_id) REFERENCES DONATIONS(donation_id) ON DELETE CASCADE
);

--------------------------------------------------------------------------------
-- 4. AI_CONVERSATIONS TABLE
--------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS AI_CONVERSATIONS (
    conversation_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id TEXT NOT NULL,
    context_type TEXT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT now()
);

--------------------------------------------------------------------------------
-- 5. AI_MESSAGES TABLE
--------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS AI_MESSAGES (
    message_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL,
    sender TEXT NOT NULL,
    message_text TEXT NOT NULL,
    created_at TIMESTAMPTZ DEFAULT now(),
    CONSTRAINT fk_message_conversation FOREIGN KEY (conversation_id) REFERENCES AI_CONVERSATIONS(conversation_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_ai_messages_conversation_id ON AI_MESSAGES(conversation_id);

--------------------------------------------------------------------------------
-- ROW LEVEL SECURITY (RLS) POLICIES
--------------------------------------------------------------------------------

-- Enable RLS on all five tables
ALTER TABLE PROPOSALS ENABLE ROW LEVEL SECURITY;
ALTER TABLE DONATIONS ENABLE ROW LEVEL SECURITY;
ALTER TABLE PAYMENT_TRANSACTIONS ENABLE ROW LEVEL SECURITY;
ALTER TABLE AI_CONVERSATIONS ENABLE ROW LEVEL SECURITY;
ALTER TABLE AI_MESSAGES ENABLE ROW LEVEL SECURITY;

-- 1. PROPOSALS: Owner-only access (user_id = auth.uid())
CREATE POLICY "Users can manage their own proposals"
    ON PROPOSALS
    FOR ALL
    USING (user_id::text = auth.uid()::text)
    WITH CHECK (user_id::text = auth.uid()::text);

-- 2. DONATIONS: Donor-only access (donor_id = auth.uid())
CREATE POLICY "Users can manage their own donations"
    ON DONATIONS
    FOR ALL
    USING (donor_id::text = auth.uid()::text)
    WITH CHECK (donor_id::text = auth.uid()::text);

-- 3. PAYMENT_TRANSACTIONS: Access via donation ownership (SELECT/INSERT only)
CREATE POLICY "Users can view transactions for their donations"
    ON PAYMENT_TRANSACTIONS
    FOR SELECT
    USING (
        EXISTS (
            SELECT 1 FROM DONATIONS
            WHERE DONATIONS.donation_id = PAYMENT_TRANSACTIONS.donation_id
            AND DONATIONS.donor_id::text = auth.uid()::text
        )
    );

CREATE POLICY "Users can insert transactions for their donations"
    ON PAYMENT_TRANSACTIONS
    FOR INSERT
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM DONATIONS
            WHERE DONATIONS.donation_id = PAYMENT_TRANSACTIONS.donation_id
            AND DONATIONS.donor_id::text = auth.uid()::text
        )
    );

-- 4. AI_CONVERSATIONS: Owner-only access (user_id = auth.uid())
CREATE POLICY "Users can manage their own AI conversations"
    ON AI_CONVERSATIONS
    FOR ALL
    USING (user_id::text = auth.uid()::text)
    WITH CHECK (user_id::text = auth.uid()::text);

-- 5. AI_MESSAGES: Access via conversation ownership
CREATE POLICY "Users can manage messages in their AI conversations"
    ON AI_MESSAGES
    FOR ALL
    USING (
        EXISTS (
            SELECT 1 FROM AI_CONVERSATIONS
            WHERE AI_CONVERSATIONS.conversation_id = AI_MESSAGES.conversation_id
            AND AI_CONVERSATIONS.user_id::text = auth.uid()::text
        )
    )
    WITH CHECK (
        EXISTS (
            SELECT 1 FROM AI_CONVERSATIONS
            WHERE AI_CONVERSATIONS.conversation_id = AI_MESSAGES.conversation_id
            AND AI_CONVERSATIONS.user_id::text = auth.uid()::text
        )
    );

--------------------------------------------------------------------------------
-- GRANTS
--------------------------------------------------------------------------------
GRANT SELECT, INSERT, UPDATE, DELETE ON PROPOSALS TO authenticated, service_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON DONATIONS TO authenticated, service_role;
GRANT SELECT, INSERT ON PAYMENT_TRANSACTIONS TO authenticated, service_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON AI_CONVERSATIONS TO authenticated, service_role;
GRANT SELECT, INSERT, UPDATE, DELETE ON AI_MESSAGES TO authenticated, service_role;
