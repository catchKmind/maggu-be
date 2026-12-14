package com.maggu.maggu.place.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PlaceScrapsDeleteRequest(
        @Schema(description = "장소 스크랩 폴더 ID", example = "1")
        @NotNull
        Long placeFolderId,

        @Schema(description = "장소 스크랩 ID List", example = "[1, 2, 3]")
        @NotEmpty(message = "삭제할 항목을 하나 이상 선택해주세요.")
        @Size(max = 100, message = "최대 100개까지 삭제할 수 있습니다.")
        List<@NotNull Long> placeScrapIds
) {
}
