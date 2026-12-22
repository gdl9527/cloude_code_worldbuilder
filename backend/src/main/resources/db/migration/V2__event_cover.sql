-- Events get an optional cover image (uploaded or AI-generated).

ALTER TABLE events
    ADD COLUMN cover_id BIGINT UNSIGNED NULL AFTER map_id,
    ADD CONSTRAINT fk_events_cover FOREIGN KEY (cover_id) REFERENCES uploads (id) ON DELETE SET NULL;
