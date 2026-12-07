package com.maggu.maggu.community.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class StickerReactionResponse {
    private Long postId;
    private Long toggledStickerId; // 방금 단 스티커. 취소면 null
    private List<Long> myReactionStickerIds;
    private List<StickerReactionItem> stickerReactions;
}