package com.maggu.maggu.community.service;

import com.maggu.maggu.community.dto.response.StickerReactionItem;
import com.maggu.maggu.community.dto.response.StickerReactionResponse;
import com.maggu.maggu.community.entity.PostCategory;
import com.maggu.maggu.community.entity.PostStickerReaction;
import com.maggu.maggu.community.repository.PostStickerReactionRepository;
import com.maggu.maggu.global.entity.enums.Provider;
import com.maggu.maggu.post.entity.Post;
import com.maggu.maggu.sticker.entity.Sticker;
import com.maggu.maggu.sticker.entity.StickerType;
import com.maggu.maggu.sticker.repository.StickerRepository;
import com.maggu.maggu.user.entity.AppUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class StickerReactionServiceTest {

    @Mock
    private PostStickerReactionRepository reactionRepository;

    @Mock
    private StickerRepository stickerRepository;

    @Mock
    private PostQueryService postQueryService;

    @InjectMocks
    private StickerReactionService stickerReactionService;

    @Nested
    @DisplayName("react")
    class React {

        @Test
        @DisplayName("다른 스티커를 달면 기존 스티커를 유지한 채 추가한다")
        void addsAnotherStickerWithoutReplacing() {
            AppUser user = appUser(1L);
            Post post = post(10L, user);
            Sticker heart = sticker(1L, "heart");
            given(postQueryService.getActivePost(10L)).willReturn(post);
            given(stickerRepository.findById(1L)).willReturn(Optional.of(heart));
            given(reactionRepository.findByPostAndUserAndSticker(post, user, heart)).willReturn(Optional.empty());
            given(postQueryService.getStickerReactions(post, user)).willReturn(List.of(
                    new StickerReactionItem(2L, "https://cdn/smile.png", 1, true),
                    new StickerReactionItem(1L, "https://cdn/heart.png", 1, true)
            ));

            StickerReactionResponse result = stickerReactionService.react(user, 10L, 1L);

            assertThat(result.getToggledStickerId()).isEqualTo(1L);
            assertThat(result.getMyReactionStickerIds()).containsExactlyInAnyOrder(1L, 2L);
            verify(reactionRepository).saveAndFlush(any(PostStickerReaction.class));
            verify(reactionRepository, never()).delete(any());
        }

        @Test
        @DisplayName("다른 사람이 단 스티커를 누르면 내 공감이 추가되고 기존 스티커는 유지된다")
        void addsEmpathyToSomeoneElsesSticker() {
            AppUser me = appUser(2L);
            AppUser writer = appUser(1L);
            Post post = post(10L, writer);
            Sticker heart = sticker(1L, "heart");
            given(postQueryService.getActivePost(10L)).willReturn(post);
            given(stickerRepository.findById(1L)).willReturn(Optional.of(heart));
            given(reactionRepository.findByPostAndUserAndSticker(post, me, heart)).willReturn(Optional.empty());
            given(postQueryService.getStickerReactions(post, me)).willReturn(List.of(
                    new StickerReactionItem(1L, "https://cdn/heart.png", 2, true),
                    new StickerReactionItem(2L, "https://cdn/smile.png", 1, true)
            ));

            StickerReactionResponse result = stickerReactionService.react(me, 10L, 1L);

            assertThat(result.getToggledStickerId()).isEqualTo(1L);
            assertThat(result.getMyReactionStickerIds()).containsExactlyInAnyOrder(1L, 2L);
            verify(reactionRepository).saveAndFlush(any(PostStickerReaction.class));
            verify(reactionRepository, never()).delete(any());
        }

        @Test
        @DisplayName("같은 스티커를 다시 누르면 그 스티커만 취소한다")
        void togglesOffOnlyThatSticker() {
            AppUser user = appUser(1L);
            Post post = post(10L, user);
            Sticker heart = sticker(1L, "heart");
            PostStickerReaction existing = PostStickerReaction.builder().post(post).user(user).sticker(heart).build();
            given(postQueryService.getActivePost(10L)).willReturn(post);
            given(stickerRepository.findById(1L)).willReturn(Optional.of(heart));
            given(reactionRepository.findByPostAndUserAndSticker(post, user, heart)).willReturn(Optional.of(existing));
            given(postQueryService.getStickerReactions(post, user)).willReturn(List.of(
                    new StickerReactionItem(2L, "https://cdn/smile.png", 1, true)
            ));

            StickerReactionResponse result = stickerReactionService.react(user, 10L, 1L);

            assertThat(result.getToggledStickerId()).isNull();
            assertThat(result.getMyReactionStickerIds()).containsExactly(2L);
            verify(reactionRepository).delete(existing);
            verify(reactionRepository, never()).saveAndFlush(any());
        }
    }

    private Sticker sticker(Long id, String name) {
        Sticker sticker = Sticker.builder()
                .name(name)
                .imageUrl("STICKER/" + id + ".png")
                .type(StickerType.MASTER)
                .build();
        ReflectionTestUtils.setField(sticker, "id", id);
        return sticker;
    }

    private Post post(Long id, AppUser writer) {
        Post post = Post.builder()
                .user(writer)
                .slug("slug" + id)
                .title("제목")
                .content("본문")
                .category(PostCategory.RECOMMEND)
                .build();
        ReflectionTestUtils.setField(post, "id", id);
        return post;
    }

    private AppUser appUser(Long id) {
        AppUser user = AppUser.builder()
                .provider(Provider.APPLE)
                .providerUserId("apple-" + id)
                .email("user" + id + "@test.com")
                .nickname("유저" + id)
                .build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
