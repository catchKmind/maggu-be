package com.maggu.maggu.community.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PostUpdateResponse {
    private Long postId;
    private boolean updated;
}
