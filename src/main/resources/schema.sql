-- 지도 bbox 조회용 공간 인덱스
CREATE INDEX IF NOT EXISTS idx_tour_spot_location ON tour_spot USING GIST (location);

ALTER TABLE tour_spot ALTER COLUMN title TYPE varchar(500);
ALTER TABLE tour_spot ALTER COLUMN address TYPE varchar(500);