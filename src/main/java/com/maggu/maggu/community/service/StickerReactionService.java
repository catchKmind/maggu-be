package com.maggu.maggu.community.service;

import com.maggu.maggu.community.dto.response.StickerReactionItem;
import com.maggu.maggu.community.dto.response.StickerReactionResponse;
import com.maggu.maggu.post.entity.Post;
import com.maggu.maggu.community.entity.PostStickerReaction;
import com.maggu.maggu.sticker.entity.Sticker;
import com.maggu.maggu.community.repository.PostStickerReactionRepository;
import com.maggu.maggu.sticker.repository.StickerRepository;
import com.maggu.maggu.global.exception.BusinessException;
import com.maggu.maggu.global.exception.ErrorCode;
import com.maggu.maggu.user.entity.AppUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class StickerReactionService {

    private final PostStickerReactionRepository reactionRepository;
    private final StickerRepository stickerRepository;
    private final PostQueryService postQueryService;

    // 한 게시글에 스티커 여러 개 가능. 같은 스티커 재클릭 시 그 스티커만 취소
    public StickerReactionResponse react(AppUser user, Long postId, Long stickerId) {
        Post post = postQueryService.getActivePost(postId);
        Sticker sticker = stickerRepository.findById(stickerId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STICKER_NOT_FOUND));

        Optional<PostStickerReaction> existing = reactionRepository.findByPostAndUserAndSticker(post, user, sticker);
        Long toggledStickerId = stickerId;
        if (existing.isPresent()) {
            reactionRepository.delete(existing.get());
            reactionRepository.flush();
            toggledStickerId = null;
        } else {
            reactionRepository.saveAndFlush(PostStickerReaction.builder().post(post).user(user).sticker(sticker).build());
        }

        List<StickerReactionItem> stickerReactions = postQueryService.getStickerReactions(post, user);
        List<Long> myReactionStickerIds = stickerReactions.stream()
                .filter(StickerReactionItem::reactedByMe)
                .map(StickerReactionItem::stickerId)
                .toList();
        return StickerReactionResponse.builder()
                .postId(postId)
                .toggledStickerId(toggledStickerId)
                .myReactionStickerIds(myReactionStickerIds)
                .stickerReactions(stickerReactions)
                .build();
    }
}
