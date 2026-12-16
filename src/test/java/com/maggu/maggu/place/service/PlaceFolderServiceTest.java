package com.maggu.maggu.place.service;

import com.maggu.maggu.global.entity.enums.Provider;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PlaceFolderServiceTest {

    @Mock
    private PlaceFolderRepository placeFolderRepository;

    @Mock
    private PlaceScrapRepository placeScrapRepository;

    @InjectMocks
    private PlaceFolderService placeFolderService;

    @Nested
    @DisplayName("getPlaceFolders")
    class GetPlaceFolders {

        @Test
        @DisplayName("유저의 장소 스크랩 폴더 목록을 기본 폴더가 먼저 오도록 응답 DTO로 변환해 반환한다")
        void returnsPlaceFoldersOwnedByUser() {
            AppUser user = appUser("나그네");
            PlaceFolder defaultFolder = placeFolder(1L, user, "내 장소", "❤️", true);
            PlaceFolder customFolder = placeFolder(2L, user, "가보고 싶은 곳", "✈️", false);
            given(placeFolderRepository.findAllByUserOrderByIsDefaultDescCreatedAtAsc(user))
                    .willReturn(List.of(defaultFolder, customFolder));

            List<PlaceFolderResponse> result = placeFolderService.getPlaceFolders(user);

            assertThat(result).extracting(PlaceFolderResponse::placeFolderId).containsExactly(1L, 2L);
            assertThat(result).extracting(PlaceFolderResponse::name).containsExactly("내 장소", "가보고 싶은 곳");
            assertThat(result).extracting(PlaceFolderResponse::icon).containsExactly("❤️", "✈️");
            assertThat(result).extracting(PlaceFolderResponse::isDefault).containsExactly(true, false);
            verify(placeFolderRepository, never()).save(any());
        }

        @Test
        @DisplayName("기본 폴더가 없으면 목록 조회 때 기본 폴더를 만들고 다시 조회한다")
        void createsDefaultFolderWhenMissing() {
            AppUser user = appUser("나그네");
            PlaceFolder defaultFolder = placeFolder(1L, user, "내 장소", "❤️", true);
            given(placeFolderRepository.findAllByUserOrderByIsDefaultDescCreatedAtAsc(user))
                    .willReturn(List.of())
                    .willReturn(List.of(defaultFolder));
            given(placeFolderRepository.save(any(PlaceFolder.class))).willReturn(defaultFolder);

            List<PlaceFolderResponse> result = placeFolderService.getPlaceFolders(user);

            assertThat(result).extracting(PlaceFolderResponse::placeFolderId).containsExactly(1L);
            assertThat(result.get(0).isDefault()).isTrue();
            verify(placeFolderRepository).save(any(PlaceFolder.class));
        }

    }

    @Nested
    @DisplayName("createPlaceFolder")
    class CreatePlaceFolder {

        @Test
        @DisplayName("중복된 이름이 없으면 기본 폴더가 아닌 상태로 저장하고, 저장된 id/name/icon을 응답으로 반환한다")
        void createsFolderAndReturnsSavedInfo() {
            AppUser user = appUser("나그네");
            PlaceFolderCreateRequest request = new PlaceFolderCreateRequest("여행", "🐠");
            given(placeFolderRepository.existsByUserAndName(user, "여행")).willReturn(false);
            given(placeFolderRepository.saveAndFlush(any(PlaceFolder.class))).willAnswer(invocation -> {
                PlaceFolder toSave = invocation.getArgument(0);
                ReflectionTestUtils.setField(toSave, "id", 10L);
                return toSave;
            });

            PlaceFolderCreateResponse result = placeFolderService.createPlaceFolder(user, request);

            assertThat(result.placeFolderId()).isEqualTo(10L);
            assertThat(result.name()).isEqualTo("여행");
            assertThat(result.icon()).isEqualTo("🐠");
        }

        @Test
        @DisplayName("생성되는 폴더는 항상 기본 폴더가 아닌 상태(isDefault=false)로 저장한다")
        void alwaysSavesAsNonDefaultFolder() {
            AppUser user = appUser("나그네");
            PlaceFolderCreateRequest request = new PlaceFolderCreateRequest("여행", "🐠");
            given(placeFolderRepository.existsByUserAndName(user, "여행")).willReturn(false);
            ArgumentCaptor<PlaceFolder> captor = ArgumentCaptor.forClass(PlaceFolder.class);
            given(placeFolderRepository.saveAndFlush(captor.capture())).willAnswer(invocation -> invocation.getArgument(0));

            placeFolderService.createPlaceFolder(user, request);

            assertThat(captor.getValue().isDefault()).isFalse();
            assertThat(captor.getValue().getUser()).isEqualTo(user);
        }

        @Test
        @DisplayName("같은 유저가 이미 같은 이름의 폴더를 가지고 있으면 예외를 던지고 저장하지 않는다")
        void throwsWhenNameAlreadyExistsForUser() {
            AppUser user = appUser("나그네");
            PlaceFolderCreateRequest request = new PlaceFolderCreateRequest("여행", "🐠");
            given(placeFolderRepository.existsByUserAndName(user, "여행")).willReturn(true);

            assertThatThrownBy(() -> placeFolderService.createPlaceFolder(user, request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_NAME_DUPLICATE));

            verify(placeFolderRepository, never()).saveAndFlush(any());
        }
    }

    @Nested
    @DisplayName("createDefaultPlaceFolder")
    class CreateDefaultPlaceFolder {

        @Test
        @DisplayName("유저 가입 시 호출되면 기본 폴더를 고정된 이름/아이콘으로 생성한다")
        void createsDefaultFolderWithFixedNameAndIcon() {
            AppUser user = appUser("나그네");
            ArgumentCaptor<PlaceFolder> captor = ArgumentCaptor.forClass(PlaceFolder.class);
            given(placeFolderRepository.save(captor.capture())).willAnswer(invocation -> invocation.getArgument(0));

            placeFolderService.createDefaultPlaceFolder(user);

            assertThat(captor.getValue().isDefault()).isTrue();
            assertThat(captor.getValue().getUser()).isEqualTo(user);
            assertThat(captor.getValue().getName()).isNotBlank();
            assertThat(captor.getValue().getIcon()).isNotBlank();
        }
    }

    @Nested
    @DisplayName("deletePlaceFolders")
    class DeletePlaceFolders {

        @Test
        @DisplayName("폴더 안의 스크랩을 먼저 삭제한 뒤 폴더를 삭제하고, 삭제된 폴더 ID를 반환한다")
        void deletesScrapsBeforeFolders() {
            AppUser user = appUser("나그네");
            List<PlaceFolder> folders = List.of(
                    placeFolder(2L, user, "가보고 싶은 곳", "✈️", false),
                    placeFolder(3L, user, "가본 곳", "📍", false));
            given(placeFolderRepository.findAllByIdInAndUser(List.of(2L, 3L), user)).willReturn(folders);

            PlaceDeleteResponse result = placeFolderService.deletePlaceFolders(
                    user, new PlaceFoldersDeleteRequest(List.of(2L, 3L)));

            assertThat(result.deletedIds()).containsExactly(2L, 3L);
            // FK에 ON DELETE CASCADE가 없어 순서가 바뀌면 폴더 삭제가 실패한다
            InOrder inOrder = inOrder(placeScrapRepository, placeFolderRepository);
            inOrder.verify(placeScrapRepository).deleteAllByPlaceFolders(folders);
            inOrder.verify(placeFolderRepository).deleteAllInBatch(folders);
        }

        @Test
        @DisplayName("조회되지 않는 ID(없는 폴더, 다른 유저의 폴더)가 섞여 있으면 건너뛰고 실제로 삭제된 ID만 반환한다")
        void skipsIdsNotFound() {
            AppUser user = appUser("나그네");
            List<PlaceFolder> found = List.of(placeFolder(2L, user, "가보고 싶은 곳", "✈️", false));
            given(placeFolderRepository.findAllByIdInAndUser(List.of(2L, 999L), user)).willReturn(found);

            PlaceDeleteResponse result = placeFolderService.deletePlaceFolders(
                    user, new PlaceFoldersDeleteRequest(List.of(2L, 999L)));

            assertThat(result.deletedIds()).containsExactly(2L);
            verify(placeScrapRepository).deleteAllByPlaceFolders(found);
            verify(placeFolderRepository).deleteAllInBatch(found);
        }

        @Test
        @DisplayName("삭제할 폴더가 하나도 없으면 삭제 쿼리 없이 빈 목록을 반환한다")
        void returnsEmptyWhenNothingToDelete() {
            AppUser user = appUser("나그네");
            given(placeFolderRepository.findAllByIdInAndUser(List.of(999L), user)).willReturn(List.of());

            PlaceDeleteResponse result = placeFolderService.deletePlaceFolders(
                    user, new PlaceFoldersDeleteRequest(List.of(999L)));

            assertThat(result.deletedIds()).isEmpty();
            verifyNoInteractions(placeScrapRepository);
            verify(placeFolderRepository, never()).deleteAllInBatch(any());
        }

        @Test
        @DisplayName("기본 폴더가 섞여 있으면 예외를 던지고 일반 폴더를 포함해 아무것도 삭제하지 않는다")
        void throwsWhenDefaultFolderIncluded() {
            AppUser user = appUser("나그네");
            given(placeFolderRepository.findAllByIdInAndUser(List.of(2L, 1L), user)).willReturn(List.of(
                    placeFolder(2L, user, "가보고 싶은 곳", "✈️", false),
                    placeFolder(1L, user, "내 장소", "❤️", true)));

            assertThatThrownBy(() -> placeFolderService.deletePlaceFolders(
                    user, new PlaceFoldersDeleteRequest(List.of(2L, 1L))))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_DEFAULT_NOT_DELETABLE));

            verifyNoInteractions(placeScrapRepository);
            verify(placeFolderRepository, never()).deleteAllInBatch(any());
        }
    }

    private AppUser appUser(String nickname) {
        return AppUser.builder()
                .provider(Provider.GOOGLE)
                .providerUserId("google-uid")
                .email("test@test.com")
                .nickname(nickname)
                .build();
    }

    private PlaceFolder placeFolder(Long id, AppUser user, String name, String icon, boolean isDefault) {
        PlaceFolder folder = PlaceFolder.builder()
                .user(user)
                .name(name)
                .icon(icon)
                .isDefault(isDefault)
                .build();
        ReflectionTestUtils.setField(folder, "id", id);
        return folder;
    }
}
