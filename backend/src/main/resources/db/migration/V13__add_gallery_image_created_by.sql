ALTER TABLE gallery_images
    ADD COLUMN created_by VARCHAR(150) NULL;

UPDATE gallery_images
SET created_by = uploaded_by
WHERE created_by IS NULL;

ALTER TABLE gallery_images
    MODIFY COLUMN created_by VARCHAR(150) NOT NULL;
