ALTER TABLE finance.recurrences
    ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE finance.recurrences
    ADD COLUMN IF NOT EXISTS tag VARCHAR(50) NOT NULL DEFAULT 'Recorrente';

ALTER TABLE finance.recurrences
    ADD COLUMN IF NOT EXISTS day_of_month INTEGER;

UPDATE finance.recurrences
SET day_of_month = EXTRACT(DAY FROM start_date)::INTEGER
WHERE day_of_month IS NULL;

ALTER TABLE finance.recurrences
    ALTER COLUMN day_of_month SET NOT NULL;

INSERT INTO finance.category (id, created_at, updated_at, name, user_id)
SELECT gen_random_uuid(), NOW(), NOW(), 'Outros', u.id
FROM app_auth.users u
WHERE NOT EXISTS (
    SELECT 1
    FROM finance.category c
    WHERE c.user_id = u.id
      AND c.name = 'Outros'
);

UPDATE finance.transactions t
SET category_id = c.id
FROM finance.category c
WHERE t.category_id IS NULL
  AND c.user_id = t.user_id
  AND c.name = 'Outros';

UPDATE finance.recurrences r
SET category_id = c.id
FROM finance.category c
WHERE r.category_id IS NULL
  AND c.user_id = r.user_id
  AND c.name = 'Outros';
