DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM person_documents) OR EXISTS (SELECT 1 FROM task_visits WHERE photo_encrypted IS NOT NULL) THEN
        RAISE EXCEPTION 'Images are still stored in the database. Reset the database, then start PONLEU again.';
    END IF;
END $$;

CREATE TABLE images (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    file_name text NOT NULL UNIQUE,
    content_type text NOT NULL,
    size_bytes integer NOT NULL,
    sha256 text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT images_file_name_check CHECK (file_name ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.bin$'),
    CONSTRAINT images_content_type_check CHECK (content_type IN ('image/jpeg', 'image/png')),
    CONSTRAINT images_size_bytes_check CHECK (size_bytes BETWEEN 1 AND 5242880),
    CONSTRAINT images_sha256_check CHECK (sha256 ~ '^[0-9a-f]{64}$')
);

ALTER TABLE person_documents DROP COLUMN content_type;
ALTER TABLE person_documents DROP COLUMN size_bytes;
ALTER TABLE person_documents DROP COLUMN sha256;
ALTER TABLE person_documents DROP COLUMN content_encrypted;
ALTER TABLE person_documents ADD COLUMN image_id bigint NOT NULL REFERENCES images (id);
ALTER TABLE person_documents ADD CONSTRAINT person_documents_image_id_key UNIQUE (image_id);

ALTER TABLE task_visits DROP CONSTRAINT task_visits_submitted_check;
ALTER TABLE task_visits DROP CONSTRAINT task_visits_photo_check;
ALTER TABLE task_visits DROP COLUMN photo_content_type;
ALTER TABLE task_visits DROP COLUMN photo_size_bytes;
ALTER TABLE task_visits DROP COLUMN photo_sha256;
ALTER TABLE task_visits DROP COLUMN photo_encrypted;
ALTER TABLE task_visits ADD COLUMN photo_image_id bigint REFERENCES images (id);
ALTER TABLE task_visits ADD CONSTRAINT task_visits_photo_image_id_key UNIQUE (photo_image_id);
ALTER TABLE task_visits ADD CONSTRAINT task_visits_submitted_check CHECK (submitted_at IS NULL OR photo_image_id IS NOT NULL);
