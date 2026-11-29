package com.maggu.maggu.community.controller;

import com.maggu.maggu.community.dto.response.CommentDeleteResponse;
import com.maggu.maggu.community.service.CommentService;
import com.maggu.maggu.community.service.StickerReactionService;
import com.maggu.maggu.global.entity.enums.Provider;
import com.maggu.maggu.global.exception.BusinessException;
import com.maggu.maggu.global.exception.ErrorCode;
import com.maggu.maggu.global.security.CustomUserDetails;
import com.maggu.maggu.global.security.jwt.JwtAuthenticationFilter;
import com.maggu.maggu.user.entity.AppUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CommentController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = JwtAuthenticationFilter.class))
@AutoConfigureMockMvc(addFilters = false)
class CommentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CommentService commentService;

    @MockitoBean
    private StickerReactionService stickerReactionService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("DELETE /api/v1/community/posts/{postId}/comments/{commentId}")
    class DeleteComment {

        @Test
        @DisplayName("본인 댓글이면 삭제된다")
        void deletesComment() throws Exception {
            authenticateAs(appUser(1L));
            given(commentService.deleteComment(any(), eq(10L), eq(3L)))
                    .willReturn(CommentDeleteResponse.builder().commentId(3L).deleted(true).build());

            mockMvc.perform(delete("/api/v1/community/posts/10/comments/3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.commentId").value(3))
                    .andExpect(jsonPath("$.data.deleted").value(true));

            verify(commentService).deleteComment(any(), eq(10L), eq(3L));
        }

        @Test
        @DisplayName("다른 사람 댓글이면 403을 반환한다")
        void returnsForbiddenWhenNotAuthor() throws Exception {
            authenticateAs(appUser(2L));
            willThrow(new BusinessException(ErrorCode.COMMENT_ACCESS_DENIED))
                    .given(commentService).deleteComment(any(), eq(10L), eq(3L));

            mockMvc.perform(delete("/api/v1/community/posts/10/comments/3"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("COMMENT-003"));
        }

        @Test
        @DisplayName("인증이 없으면 401을 반환하고 서비스는 호출하지 않는다")
        void returnsUnauthorizedWhenNotAuthenticated() throws Exception {
            mockMvc.perform(delete("/api/v1/community/posts/10/comments/3"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("AUTH-002"));

            verifyNoInteractions(commentService);
        }
    }

    private void authenticateAs(AppUser user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new CustomUserDetails(user), null, List.of()));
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
