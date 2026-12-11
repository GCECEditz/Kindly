-- KINDLY APP - SUPABASE DDL SCHEMA & SECURITY MIGRATION SCRIPT
-- App-side table mappings are defined in app/src/main/java/com/example/data/DbTables.kt

--------------------------------------------------------------------------------
-- KINDLY APP - SUPABASE TWELVE-TABLE SCHEMA
--------------------------------------------------------------------------------

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

--------------------------------------------------------------------------------
-- PERMISSIONS & GRANTS FOR SUPABASE ROLES (anon, authenticated, service_role)
--------------------------------------------------------------------------------
GRANT USAGE ON SCHEMA public TO postgres, anon, authenticated, service_role;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO postgres, anon, authenticated, service_role;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO postgres, anon, authenticated, service_role;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON TABLES TO postgres, anon, authenticated, service_role;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT ALL ON SEQUENCES TO postgres, anon, authenticated, service_role;


-- 1. USERS
CREATE TABLE IF NOT EXISTS users (
    user_id VARCHAR PRIMARY KEY,
    display_name VARCHAR NOT NULL,
    email VARCHAR NOT NULL,
    avatar_url VARCHAR NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. NGOS
CREATE TABLE IF NOT EXISTS ngos (
    ngo_id VARCHAR PRIMARY KEY,
    name VARCHAR NOT NULL,
    description TEXT NULL,
    contact_email VARCHAR NOT NULL,
    logo_url VARCHAR NULL,
    donation_channel_url VARCHAR NULL,
    document_template_url VARCHAR NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 3. PROPOSALS
CREATE TABLE IF NOT EXISTS proposals (
    proposal_id VARCHAR PRIMARY KEY,
    user_id VARCHAR NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    ngo_id VARCHAR NOT NULL REFERENCES ngos(ngo_id) ON DELETE CASCADE,
    title VARCHAR NOT NULL,
    body TEXT NOT NULL,
    document_url VARCHAR NULL,
    status VARCHAR NOT NULL DEFAULT 'draft',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at TIMESTAMPTZ NULL,
    CONSTRAINT chk_proposal_status CHECK (status IN ('draft', 'sent', 'approved', 'rejected'))
);

-- 4. DONATIONS
CREATE TABLE IF NOT EXISTS donations (
    donation_id VARCHAR PRIMARY KEY,
    donor_id VARCHAR NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    ngo_id VARCHAR NOT NULL REFERENCES ngos(ngo_id) ON DELETE CASCADE,
    amount NUMERIC NOT NULL,
    personal_message TEXT NULL,
    payment_method VARCHAR NOT NULL,
    donor_display_name VARCHAR NULL,
    status VARCHAR NOT NULL DEFAULT 'pending',
    platform_fee NUMERIC NOT NULL,
    ngo_share NUMERIC NOT NULL,
    expires_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_donation_status CHECK (status IN ('pending', 'confirmed', 'failed', 'retracted', 'expired', 'refunded', 'voided'))
);

-- 5. PAYMENT_TRANSACTIONS
CREATE TABLE IF NOT EXISTS payment_transactions (
    payment_id VARCHAR PRIMARY KEY,
    donation_id VARCHAR NOT NULL REFERENCES donations(donation_id) ON DELETE CASCADE,
    gateway_reference VARCHAR NULL,
    amount NUMERIC NOT NULL,
    gateway_fee NUMERIC NOT NULL,
    payment_status VARCHAR NOT NULL,
    processed_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 6. SOCIAL_POSTS
CREATE TABLE IF NOT EXISTS social_posts (
    post_id VARCHAR PRIMARY KEY,
    user_id VARCHAR NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    ngo_id VARCHAR NOT NULL REFERENCES ngos(ngo_id) ON DELETE CASCADE,
    platform VARCHAR NOT NULL,
    caption TEXT NOT NULL,
    poster_url VARCHAR NULL,
    status VARCHAR NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    posted_at TIMESTAMPTZ NULL
);

-- 7. FUNDRAISING_PROGRESS
CREATE TABLE IF NOT EXISTS fundraising_progress (
    progress_id VARCHAR PRIMARY KEY,
    ngo_id VARCHAR NOT NULL REFERENCES ngos(ngo_id) ON DELETE CASCADE,
    created_by VARCHAR NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    starting_amount NUMERIC NOT NULL DEFAULT 0,
    goal_amount NUMERIC NOT NULL DEFAULT 500,
    donation_channel_url VARCHAR NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 8. MILESTONE_AWARDS
CREATE TABLE IF NOT EXISTS milestone_awards (
    award_id VARCHAR PRIMARY KEY,
    progress_id VARCHAR NOT NULL REFERENCES fundraising_progress(progress_id) ON DELETE CASCADE,
    threshold_percent INTEGER NOT NULL,
    awarded_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 9. BUDGETS
CREATE TABLE IF NOT EXISTS budgets (
    budget_id VARCHAR PRIMARY KEY,
    user_id VARCHAR NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    name VARCHAR NOT NULL,
    description TEXT NULL,
    spreadsheet_url VARCHAR NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 10. NOTIFICATIONS
CREATE TABLE IF NOT EXISTS notifications (
    notification_id VARCHAR PRIMARY KEY,
    user_id VARCHAR NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    event_type VARCHAR NOT NULL,
    event_text TEXT NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 11. AI_CONVERSATIONS
CREATE TABLE IF NOT EXISTS ai_conversations (
    conversation_id VARCHAR PRIMARY KEY,
    user_id VARCHAR NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    context_type VARCHAR NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 12. AI_MESSAGES
CREATE TABLE IF NOT EXISTS ai_messages (
    message_id VARCHAR PRIMARY KEY,
    conversation_id VARCHAR NOT NULL REFERENCES ai_conversations(conversation_id) ON DELETE CASCADE,
    sender VARCHAR NOT NULL,
    message_text TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
