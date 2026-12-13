-- 지도 bbox 조회용 공간 인덱스
CREATE INDEX IF NOT EXISTS idx_tour_spot_location ON tour_spot USING GIST (location);

ALTER TABLE tour_spot ALTER COLUMN title TYPE varchar(500);
ALTER TABLE tour_spot ALTER COLUMN address TYPE varchar(500);

-- 유저당 게시글당 스티커 1개 제약은 ddl-auto가 안 지움. 다른 사람 스티커 추가 공감/내 스티커 여러 개가 막히므로 제거
ALTER TABLE IF EXISTS post_sticker_reaction DROP CONSTRAINT IF EXISTS uq_reaction_post_user;

DO $$
BEGIN
    IF to_regclass('post_sticker_reaction') IS NOT NULL
       AND NOT EXISTS (
           SELECT 1 FROM pg_constraint WHERE conname = 'uq_reaction_post_user_sticker'
       ) THEN
        ALTER TABLE post_sticker_reaction
            ADD CONSTRAINT uq_reaction_post_user_sticker UNIQUE (post_id, user_id, sticker_id);
    END IF;
END $$;