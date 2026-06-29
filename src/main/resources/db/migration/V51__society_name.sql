-- V51: The society is the residential complex (e.g. "Prestige Lakeside Habitat"),
-- distinct from the academy/program brand that runs inside it. Give the umbrella its
-- own name + banner; the academy name becomes the "sports run by …" sub-label.

ALTER TABLE academies ADD COLUMN IF NOT EXISTS society_name VARCHAR(120);
ALTER TABLE academies ADD COLUMN IF NOT EXISTS society_banner_url VARCHAR(500);
