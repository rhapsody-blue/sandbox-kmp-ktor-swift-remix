-- Users and self-issued tokens, ported from sandbox-swift-axum (api/db/migrations/0001 at 03654e6).
-- Keep in sync with users/UsersTables.kt, auth/RefreshTokensTable.kt, and tasks/TasksTable.kt
-- (checked by DatabaseSchemaTest).

CREATE TABLE "users" (
    "id" UUID NOT NULL,
    "display_name" TEXT NOT NULL,
    "role" VARCHAR(20) NOT NULL,
    "created_at" TIMESTAMPTZ(6) NOT NULL,
    PRIMARY KEY ("id"),
    CONSTRAINT "users_role" CHECK ("role" IN ('USER', 'ADMIN'))
);

-- One row per sign-in method of a user. For `password` the subject is the normalized email address.
CREATE TABLE "user_identities" (
    "provider" TEXT NOT NULL,
    "subject" TEXT NOT NULL,
    "user_id" UUID NOT NULL,
    "email" TEXT,
    "created_at" TIMESTAMPTZ(6) NOT NULL,
    PRIMARY KEY ("provider", "subject"),
    CONSTRAINT "user_identities_provider" CHECK ("provider" IN ('password')),
    CONSTRAINT "user_identities_user_id_fkey"
        FOREIGN KEY ("user_id") REFERENCES "users" ("id") ON DELETE CASCADE
);
CREATE INDEX "index_user_identities_by_user_id" ON "user_identities" ("user_id");

-- argon2id PHC strings.
CREATE TABLE "password_credentials" (
    "user_id" UUID NOT NULL,
    "password_hash" TEXT NOT NULL,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,
    PRIMARY KEY ("user_id"),
    CONSTRAINT "password_credentials_user_id_fkey"
        FOREIGN KEY ("user_id") REFERENCES "users" ("id") ON DELETE CASCADE
);

-- Only SHA-256 hashes of refresh tokens. Tokens rotated from one sign-in share `family_id`.
CREATE TABLE "refresh_tokens" (
    "id" UUID NOT NULL,
    "user_id" UUID NOT NULL,
    "family_id" UUID NOT NULL,
    "token_hash" TEXT NOT NULL,
    "expires_at" TIMESTAMPTZ(6) NOT NULL,
    "used_at" TIMESTAMPTZ(6),
    "revoked_at" TIMESTAMPTZ(6),
    "created_at" TIMESTAMPTZ(6) NOT NULL,
    PRIMARY KEY ("id"),
    CONSTRAINT "refresh_tokens_user_id_fkey"
        FOREIGN KEY ("user_id") REFERENCES "users" ("id") ON DELETE CASCADE
);
CREATE INDEX "index_refresh_tokens_by_user_id" ON "refresh_tokens" ("user_id");
CREATE INDEX "index_refresh_tokens_by_family_id" ON "refresh_tokens" ("family_id");
CREATE UNIQUE INDEX "index_refresh_tokens_by_token_hash" ON "refresh_tokens" ("token_hash");

-- Tasks created before authentication have no owner, and NOT NULL owner_id can't be added while they
-- exist. This sandbox has only development data, so they are deleted (`make seed` adds them again).
DELETE FROM "tasks";
ALTER TABLE "tasks"
    ADD COLUMN "owner_id" UUID NOT NULL,
    -- Deleting a user deletes their tasks.
    ADD CONSTRAINT "tasks_owner_id_fkey"
        FOREIGN KEY ("owner_id") REFERENCES "users" ("id") ON DELETE CASCADE;
CREATE INDEX "index_tasks_by_owner_id" ON "tasks" ("owner_id");
