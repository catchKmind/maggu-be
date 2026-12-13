package com.maggu.maggu.community.dto.response;

import com.maggu.maggu.community.entity.PostCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Getter
@Builder
public class PostDetailResponse {
    private Long postId;
    private String slug;
    private String writerNickname;

    @Schema(description = "작성자 프로필 이미지 URL, 없으면 null")
    private String writerProfileImageUrl;

    private String content;
    private List<String> imageUrls;
    private String placeName;
    private Double latitude;
    private Double longitude;
    private String tourismContentId;
    private PostCategory category;
    private int scrapCount;
    private boolean scrappedByMe;
    private Map<String, Long> stickerReactionCounts;
    private List<Long> myReactionStickerIds;
    private List<StickerReactionItem> stickerReactions;
    private Instant createdAt;
    private Instant updatedAt;
}