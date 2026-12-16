package com.maggu.maggu.place.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.util.List;

@Builder
public record PlaceDeleteResponse(
        @Schema(description = "실제로 삭제된 ID 목록", example = "[1, 2, 3]")
        List<Long> deletedIds
) {
}
