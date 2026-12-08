-- Ported from sandbox-swift-axum (api/db/migrations/0000_create_tasks.sql at ab192b3).
-- Keep in sync with tasks/TasksTable.kt (checked by DatabaseSchemaTest) and with
-- TaskValidator in shared (the CHECK constraints back up its limits).
CREATE TABLE "tasks" (
    "id" UUID NOT NULL,
    "title" TEXT NOT NULL,
    "description" TEXT,
    "status" VARCHAR(20) NOT NULL,
    "priority" VARCHAR(20) NOT NULL,
    "due_date" TIMESTAMPTZ(6),
    "created_at" TIMESTAMPTZ(6) NOT NULL,
    "updated_at" TIMESTAMPTZ(6) NOT NULL,
    PRIMARY KEY ("id"),
    CONSTRAINT "tasks_title_length" CHECK (char_length("title") BETWEEN 1 AND 200),
    CONSTRAINT "tasks_description_length" CHECK (char_length("description") <= 2000),
    CONSTRAINT "tasks_status" CHECK ("status" IN ('TODO', 'IN_PROGRESS', 'DONE')),
    CONSTRAINT "tasks_priority" CHECK ("priority" IN ('LOW', 'MEDIUM', 'HIGH'))
);

-- The list endpoint returns the newest tasks first.
CREATE INDEX "index_tasks_by_created_at" ON "tasks" ("created_at" DESC);
