package com.maggu.maggu.community.dto.response;

import com.maggu.maggu.community.entity.PostCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.List;

@Getter
@Builder
public class PostSummaryResponse {
    private Long postId;
    private String slug;
    private String writerNickname;

    @Schema(description = "작성자 프로필 이미지 URL, 없으면 null")
    private String writerProfileImageUrl;
    private String content;
    private List<String> imageUrls;
    private String placeName;
    private PostCategory category;

    private long reactionCount;
    private boolean reactedByMe;
    private List<StickerReactionItem> stickerReactions;

    private int scrapCount;
    private long commentCount;
    private boolean scrappedByMe;
    private Instant createdAt;
}