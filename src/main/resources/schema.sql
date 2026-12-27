-- 지도 bbox 조회용 공간 인덱스
CREATE INDEX IF NOT EXISTS idx_tour_spot_location ON tour_spot USING GIST (location);

ALTER TABLE tour_spot ALTER COLUMN title TYPE varchar(500);
ALTER TABLE tour_spot ALTER COLUMN address TYPE varchar(500);

-- 유저당 게시글당 스티커 1개 제약은 ddl-auto가 안 지움. 다른 사람 스티커 추가 공감/내 스티커 여러 개가 막히므로 제거
ALTER TABLE IF EXISTS post_sticker_reaction DROP CONSTRAINT IF EXISTS uq_reaction_post_user;

-- (post_id, user_id, sticker_id) 유니크 제약조건 재설정
ALTER TABLE IF EXISTS post_sticker_reaction DROP CONSTRAINT IF EXISTS uq_reaction_post_user_sticker;
ALTER TABLE IF EXISTS post_sticker_reaction ADD CONSTRAINT uq_reaction_post_user_sticker UNIQUE (post_id, user_id, sticker_id);

-- ddl-auto는 기존 CHECK를 안 고침. QUESTION 추가 전 제약이 질문방 insert를 막음
ALTER TABLE IF EXISTS post DROP CONSTRAINT IF EXISTS post_category_check;
ALTER TABLE IF EXISTS post ADD CONSTRAINT post_category_check
    CHECK (category IN ('CURATION', 'INFO', 'RECOMMEND', 'QUESTION'));