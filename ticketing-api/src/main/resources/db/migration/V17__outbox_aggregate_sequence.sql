ALTER TABLE outbox_events ADD COLUMN aggregate_sequence bigint;

-- V10 was a scaffold. Preserve any imported rows in their historical display order.
WITH numbered AS (
    SELECT id, row_number() OVER (
        PARTITION BY aggregate_type, aggregate_id ORDER BY created_at, id
    ) AS seq FROM outbox_events
)
UPDATE outbox_events o SET aggregate_sequence = numbered.seq FROM numbered WHERE numbered.id = o.id;

ALTER TABLE outbox_events ALTER COLUMN aggregate_sequence SET NOT NULL;
ALTER TABLE outbox_events ADD CONSTRAINT uq_outbox_aggregate_sequence
    UNIQUE (aggregate_type, aggregate_id, aggregate_sequence);
