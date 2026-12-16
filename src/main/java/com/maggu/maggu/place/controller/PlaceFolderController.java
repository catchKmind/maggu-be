package com.maggu.maggu.place.controller;

import com.maggu.maggu.global.auth.CurrentUser;
import com.maggu.maggu.place.dto.request.PlaceFolderCreateRequest;
import com.maggu.maggu.place.dto.request.PlaceFoldersDeleteRequest;
import com.maggu.maggu.place.dto.response.PlaceDeleteResponse;
import com.maggu.maggu.place.dto.response.PlaceFolderCreateResponse;
import com.maggu.maggu.place.dto.response.PlaceFolderResponse;
import com.maggu.maggu.place.service.PlaceFolderService;
import com.maggu.maggu.user.entity.AppUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "MyPlace", description = "장소 스크랩 관련 API")
@RestController
@RequestMapping("/api/v1/my-places/folders")
@RequiredArgsConstructor
public class PlaceFolderController {

    private final PlaceFolderService placeFolderService;

    @Operation(summary = "장소 스크랩 폴더 목록 조회",
            description = "기본 폴더(내 장소)가 항상 먼저 오도록 정렬해서 반환한다.")
    @GetMapping
    public List<PlaceFolderResponse> getPlaceFolders(
            @CurrentUser AppUser user
    ) {
        return placeFolderService.getPlaceFolders(user);
    }

    @Operation(summary = "장소 스크랩 폴더 생성",
            description = "같은 이름의 폴더가 있으면 생성에 실패한다.")
    @PostMapping
    public PlaceFolderCreateResponse createPlaceFolder(
            @CurrentUser AppUser user,
            @Valid @RequestBody PlaceFolderCreateRequest request
    ) {
        return placeFolderService.createPlaceFolder(user, request);
    }

    @Operation(summary = "장소 스크랩 폴더 다중 삭제",
            description = "지정한 폴더와 그 안에 담긴 장소 스크랩을 함께 삭제한다. (한 번에 최대 100개까지 요청 가능) \n " +
                    "- 기본 폴더가 하나라도 포함되면 403(PLACE-005)을 반환하고 아무것도 삭제하지 않음 \n" +
                    "- 없는 폴더나 다른 유저의 폴더 ID는 무시 \n" +
                    "- 응답의 deletedIds에는 실제로 삭제된 폴더 ID만 포함됨")
    @PostMapping("/bulk-delete")
    public PlaceDeleteResponse deletePlaceFolders(
            @CurrentUser AppUser user,
            @Valid @RequestBody PlaceFoldersDeleteRequest request
    ) {
        return placeFolderService.deletePlaceFolders(user, request);
    }
}
