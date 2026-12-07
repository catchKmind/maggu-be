package com.maggu.maggu.community.controller;

import com.maggu.maggu.community.dto.request.PostCreateRequest;
import com.maggu.maggu.community.dto.response.*;
import com.maggu.maggu.post.dto.enums.FeedSort;
import com.maggu.maggu.community.entity.PostCategory;
import com.maggu.maggu.community.service.PostCommandService;
import com.maggu.maggu.community.service.PostFeedService;
import com.maggu.maggu.community.service.PostQueryService;
import com.maggu.maggu.global.auth.CurrentUser;
import com.maggu.maggu.global.response.CursorPageResponse;
import com.maggu.maggu.post.dto.response.PostFeedItemResponse;
import com.maggu.maggu.user.entity.AppUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/community/posts")
public class PostController {

    private final PostQueryService queryService;
    private final PostCommandService commandService;
    private final PostFeedService feedService;

    private static final int MAX_FEED_SIZE = 100;

    @PostMapping
    @Operation(summary = "게시글 작성", description = "사진은 presigned-url로 업로드한 objectKey 0~4개, 본문 500자, 카테고리(RECOMMEND/QUESTION) 필수. 사진이 있으면 위도/경도 필수. 사진 없이 본문만 올릴 때는 위치 필드를 비운다.")
    public PostCreateResponse createPost(
            @CurrentUser AppUser user,
            @Valid @RequestBody PostCreateRequest request
    ) {
        return commandService.createPost(user, request);
    }

    @GetMapping
    @Operation(summary = "커뮤니티 피드 조회", description = "카테고리 탭별(RECOMMEND/QUESTION), 최신순(latest)/스크랩 많은순(most_scrapped) 조회")
    public PageResponse<PostSummaryResponse> getFeed(
            @CurrentUser AppUser user,
            @RequestParam(required = false) PostCategory category,
            @Parameter(description = "latest / most_scrapped") @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return queryService.getFeed(category, FeedSort.fromOrDefault(sort), user, page, size);
    }

    @GetMapping("/search")
    @Operation(summary = "게시글 검색", description = "본문/장소명 키워드 검색. 정렬은 latest / most_scrapped")
    public PageResponse<PostSummaryResponse> search(
            @CurrentUser AppUser user,
            @RequestParam String keyword,
            @Parameter(description = "latest / most_scrapped") @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return queryService.search(keyword, FeedSort.fromOrDefault(sort), user, page, size);
    }

    @GetMapping("/{postId}")
    @Operation(summary = "게시글 상세 조회")
    public PostDetailResponse getDetail(
            @CurrentUser AppUser user,
            @Parameter(description = "게시글 ID", example = "1") @PathVariable Long postId
    ) {
        return queryService.getDetail(postId, user);
    }

    @PatchMapping("/{postId}")
    @Operation(summary = "게시글 수정", description = "작성자 본인만 수정 가능. 작성 API와 같은 body. 사진 목록은 전체 교체이므로 남길 사진 objectKey도 다시 보낸다.")
    public PostUpdateResponse updatePost(
            @CurrentUser AppUser user,
            @Parameter(description = "게시글 ID", example = "1") @PathVariable Long postId,
            @Valid @RequestBody PostCreateRequest request
    ) {
        return commandService.updatePost(user, postId, request);
    }

    @DeleteMapping("/{postId}")
    @Operation(summary = "게시글 삭제", description = "작성자 본인만 삭제 가능")
    public PostDeleteResponse deletePost(
            @CurrentUser AppUser user,
            @Parameter(description = "게시글 ID", example = "1") @PathVariable Long postId
    ) {
        return commandService.deletePost(user, postId);
    }

    @GetMapping("/{postId}/share")
    @Operation(summary = "게시글 공유 링크 조회")
    public PostShareResponse share(@Parameter(description = "게시글 ID", example = "1") @PathVariable Long postId) {
        return queryService.getShareLink(postId);
    }

    @GetMapping("/search/autocomplete")
    @Operation(summary = "연관 검색어 조회 (자동완성)", description = "검색어 입력 시 장소명 기반 연관 검색어 최대 6개 제공")
    public SearchAutocompleteResponse getAutocomplete(
            @RequestParam String keyword
    ) {
        return queryService.getAutocomplete(keyword);
    }

    @GetMapping("/curation")
    @Operation(summary = "큐레이션 탭 조회", description = "주제/키워드별 상위 5개 게시글 좌우 슬라이드 카드 목록 반환")
    public List<CurationResponse> getCuration(
            @CurrentUser AppUser user
    ) {
        return queryService.getCuration(user);
    }

    @GetMapping("/feed")
    @Operation(summary = "관광지 연결 게시글 피드 조회",
            description = "특정 관광지(contentId)에 연결된 게시글을 스크랩 많은순(most_scrapped)/최신순(latest)으로 커서 기반 무한 스크롤 조회")
    public CursorPageResponse<PostFeedItemResponse> getFeedByContentId(
            @Parameter(description = "관광지 콘텐츠 ID") @RequestParam() String contentId,
            @Parameter(description = "스크랩 많은순(most_scrapped) / 최신순(latest)") @RequestParam String feedSort,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int size
    ) {
        FeedSort sort = FeedSort.from(feedSort);
        int clampSize = Math.min(size, MAX_FEED_SIZE);

        return feedService.getFeed(contentId, sort, cursor, clampSize);
    }
}