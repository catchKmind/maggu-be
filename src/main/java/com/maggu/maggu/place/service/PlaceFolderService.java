package com.maggu.maggu.place.service;

import com.maggu.maggu.global.exception.BusinessException;
import com.maggu.maggu.global.exception.ErrorCode;
import com.maggu.maggu.place.dto.request.PlaceFolderCreateRequest;
import com.maggu.maggu.place.dto.request.PlaceFoldersDeleteRequest;
import com.maggu.maggu.place.dto.response.PlaceDeleteResponse;
import com.maggu.maggu.place.dto.response.PlaceFolderCreateResponse;
import com.maggu.maggu.place.dto.response.PlaceFolderResponse;
import com.maggu.maggu.place.entity.PlaceFolder;
import com.maggu.maggu.place.repository.PlaceFolderRepository;
import com.maggu.maggu.place.repository.PlaceScrapRepository;
import com.maggu.maggu.user.entity.AppUser;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaceFolderService {
    private static final String DEFAULT_PLACE_FOLDER_NAME = "내 장소";
    private static final String DEFAULT_PLACE_FOLDER_ICON = "❤️";

    private final PlaceFolderRepository placeFolderRepository;
    private final PlaceScrapRepository placeScrapRepository;

    @Transactional
    public List<PlaceFolderResponse> getPlaceFolders(AppUser user) {
        List<PlaceFolder> folders = placeFolderRepository.findAllByUserOrderByIsDefaultDescCreatedAtAsc(user);
        if (folders.stream().noneMatch(PlaceFolder::isDefault)) {
            createDefaultPlaceFolder(user);
            folders = placeFolderRepository.findAllByUserOrderByIsDefaultDescCreatedAtAsc(user);
        }

        return folders.stream()
                .map(PlaceFolderResponse::from)
                .toList();
    }

    @Transactional
    public PlaceFolderCreateResponse createPlaceFolder(AppUser user, PlaceFolderCreateRequest request) {
        if (placeFolderRepository.existsByUserAndName(user, request.name())) {
            throw new BusinessException(ErrorCode.PLACE_FOLDER_NAME_DUPLICATE);
        }

        PlaceFolder folder;
        try {
            folder = placeFolderRepository.saveAndFlush(PlaceFolder.builder()
                    .name(request.name())
                    .icon(request.icon())
                    .isDefault(false)
                    .user(user)
                    .build());
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.PLACE_FOLDER_NAME_DUPLICATE);
        }

        return PlaceFolderCreateResponse.builder()
                .placeFolderId(folder.getId())
                .name(folder.getName())
                .icon(folder.getIcon())
                .build();
    }

    @Transactional
    public void createDefaultPlaceFolder(AppUser user) {
        placeFolderRepository.save(PlaceFolder.builder()
                .name(DEFAULT_PLACE_FOLDER_NAME)
                .icon(DEFAULT_PLACE_FOLDER_ICON)
                .isDefault(true)
                .user(user)
                .build());
    }

    @Transactional
    public PlaceDeleteResponse deletePlaceFolders(AppUser user, PlaceFoldersDeleteRequest request) {
        List<PlaceFolder> folders = placeFolderRepository.findAllByIdInAndUser(request.placeFolderIds(), user);

        if (folders.stream().anyMatch(PlaceFolder::isDefault)) {
            throw new BusinessException(ErrorCode.PLACE_FOLDER_DEFAULT_NOT_DELETABLE);
        }

        if (!folders.isEmpty()) {
            placeScrapRepository.deleteAllByPlaceFolders(folders);
            placeFolderRepository.deleteAllInBatch(folders);
        }

        return PlaceDeleteResponse.builder()
                .deletedIds(folders.stream().map(PlaceFolder::getId).toList())
                .build();
    }
}
