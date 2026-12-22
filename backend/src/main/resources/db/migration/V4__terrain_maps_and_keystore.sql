-- Maps become procedurally generated terrain maps (navigation style) instead of images.
ALTER TABLE maps
    DROP FOREIGN KEY fk_maps_image;
ALTER TABLE maps
    DROP COLUMN image_id,
    ADD COLUMN terrain_seed BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN terrain_tags VARCHAR(500) NULL;

-- AI API keys are no longer stored in the database (they live in the local keystore dir).
DROP TABLE user_settings;
