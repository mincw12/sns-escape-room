-- seq 0 is the independent reward. Existing originals remain available until re-upload.
ALTER TABLE stage_image ADD COLUMN thumbnail MEDIUMBLOB NULL;
INSERT INTO stage_image (stage_id, seq, alt_text, content_type, data)
SELECT i.stage_id, 0, i.alt_text, i.content_type, i.data
FROM stage_image i JOIN stage_reward r ON r.stage_id = i.stage_id
WHERE i.seq = 1 AND r.kind = 'PICTURE';
