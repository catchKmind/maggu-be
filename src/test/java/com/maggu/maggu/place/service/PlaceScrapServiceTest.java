package com.maggu.maggu.place.service;

import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.global.entity.enums.Provider;
import com.maggu.maggu.global.exception.BusinessException;
import com.maggu.maggu.global.exception.ErrorCode;
import com.maggu.maggu.map.client.ContentType;
import com.maggu.maggu.map.entity.TourSpot;
import com.maggu.maggu.map.repository.TourSpotRepository;
import com.maggu.maggu.place.dto.request.PlaceScrapCreateRequest;
import com.maggu.maggu.place.dto.request.PlaceScrapsDeleteRequest;
import com.maggu.maggu.place.dto.response.PlaceFolderScrapsResponse;
import com.maggu.maggu.place.dto.response.PlaceScrapCreateResponse;
import com.maggu.maggu.place.dto.response.PlaceScrapResponse;
import com.maggu.maggu.place.dto.response.PlaceScrapsDeleteResponse;
import com.maggu.maggu.place.entity.PlaceFolder;
import com.maggu.maggu.place.entity.PlaceScrap;
import com.maggu.maggu.place.repository.PlaceFolderRepository;
import com.maggu.maggu.place.repository.PlaceScrapRepository;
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
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PlaceScrapServiceTest {

    @Mock
    private PlaceFolderRepository placeFolderRepository;

    @Mock
    private PlaceScrapRepository placeScrapRepository;

    @Mock
    private StickerRepository stickerRepository;

    @Mock
    private TourSpotRepository tourSpotRepository;

    @InjectMocks
    private PlaceScrapService placeScrapService;

    @Nested
    @DisplayName("getPlaceScraps")
    class GetPlaceScraps {

        private static final int SIZE = 2;

        @Test
        @DisplayName("size+1개가 조회되면 size개만 담고 hasNext=true, 마지막 항목으로 nextCursor를 만든다")
        void returnsFirstPageWithNextCursorWhenMoreExists() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            Sticker sticker = sticker(2L, user);
            PlaceScrap first = placeScrap(103L, user, "33333", sticker, folder, Instant.parse("2026-10-03T00:00:00Z"));
            PlaceScrap second = placeScrap(102L, user, "22222", sticker, folder, Instant.parse("2026-10-02T00:00:00Z"));
            PlaceScrap extra = placeScrap(101L, user, "11111", sticker, folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(first, second, extra));
            given(placeScrapRepository.countByPlaceFolder(folder)).willReturn(3L);

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE);

            assertThat(result.placeScraps().getContent()).extracting(PlaceScrapResponse::placeScrapId)
                    .containsExactly(103L, 102L);
            assertThat(result.placeScraps().isHasNext()).isTrue();
            assertThat(result.placeScraps().getNextCursor()).isEqualTo(PlaceScrapCursor.from(second).encode());
        }

        @Test
        @DisplayName("확인용으로 더 가져온 1건은 장소 조회 대상에 넣지 않는다")
        void doesNotLookUpSpotForExtraFetchedItem() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            Sticker sticker = sticker(2L, user);
            PlaceScrap first = placeScrap(103L, user, "33333", sticker, folder, Instant.parse("2026-10-03T00:00:00Z"));
            PlaceScrap second = placeScrap(102L, user, "22222", sticker, folder, Instant.parse("2026-10-02T00:00:00Z"));
            PlaceScrap extra = placeScrap(101L, user, "11111", sticker, folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(first, second, extra));

            placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE);

            verify(tourSpotRepository).findByLocaleAndContentIdIn(AppLocale.KO, List.of("33333", "22222"));
        }

        @Test
        @DisplayName("size개 이하로 조회되면 마지막 페이지라 hasNext=false, nextCursor는 null이다")
        void returnsLastPageWithoutNextCursor() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrap only = placeScrap(101L, user, "11111", sticker(2L, user), folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(only));

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE);

            assertThat(result.placeScraps().getContent()).hasSize(1);
            assertThat(result.placeScraps().isHasNext()).isFalse();
            assertThat(result.placeScraps().getNextCursor()).isNull();
        }

        @Test
        @DisplayName("커서가 있으면 디코딩한 createdAt/id를 리포지토리에 넘긴다")
        void passesDecodedCursorToRepository() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            Instant cursorCreatedAt = Instant.parse("2026-10-02T00:00:00Z");
            String cursor = new PlaceScrapCursor(cursorCreatedAt, 102L).encode();
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, cursorCreatedAt, 102L, SIZE + 1)).willReturn(List.of());

            placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, cursor, SIZE);

            verify(placeScrapRepository).findPageByPlaceFolderId(3L, cursorCreatedAt, 102L, SIZE + 1);
        }

        @Test
        @DisplayName("totalScrapCount는 현재 페이지 크기가 아니라 폴더 전체 개수다")
        void totalScrapCountIsWholeFolderCount() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrap only = placeScrap(101L, user, "11111", sticker(2L, user), folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(only));
            given(placeScrapRepository.countByPlaceFolder(folder)).willReturn(57L);

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE);

            assertThat(result.totalScrapCount()).isEqualTo(57);
        }

        @Test
        @DisplayName("폴더 정보와 장소명/주소/스티커 ID를 응답으로 조립한다")
        void assemblesFolderInfoAndPlaceFields() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrap scrap = placeScrap(101L, user, "13579", sticker(2L, user), folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(scrap));
            given(tourSpotRepository.findByLocaleAndContentIdIn(AppLocale.KO, List.of("13579")))
                    .willReturn(List.of(tourSpot("13579", "해운대해수욕장", "부산광역시 해운대구 우동")));

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE);

            assertThat(result.placeFolder().placeFolderId()).isEqualTo(3L);
            assertThat(result.placeFolder().name()).isEqualTo("가보고 싶은 곳");
            assertThat(result.placeFolder().icon()).isEqualTo("✈️");
            assertThat(result.placeScraps().getContent())
                    .extracting(PlaceScrapResponse::placeScrapId, PlaceScrapResponse::tourismContentId,
                            PlaceScrapResponse::placeName, PlaceScrapResponse::placeAddress, PlaceScrapResponse::stickerId)
                    .containsExactly(tuple(101L, "13579", "해운대해수욕장", "부산광역시 해운대구 우동", 2L));
        }

        @Test
        @DisplayName("요청한 언어의 행으로 장소를 조회한다")
        void looksUpSpotsWithRequestedLocale() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrap scrap = placeScrap(101L, user, "264337", sticker(2L, user), folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(scrap));
            given(tourSpotRepository.findByLocaleAndContentIdIn(AppLocale.EN, List.of("264337")))
                    .willReturn(List.of(tourSpot("264337", "Gyeongbokgung Palace")));

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.EN, null, SIZE);

            assertThat(result.placeScraps().getContent()).extracting(PlaceScrapResponse::placeName)
                    .containsExactly("Gyeongbokgung Palace");
        }

        @Test
        @DisplayName("DB에 없는 장소는 페이지에서 빠지지 않고 장소명/주소만 null로 반환한다")
        void keepsScrapWithNullPlaceFieldsWhenSpotMissing() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrap scrap = placeScrap(101L, user, "13579", sticker(2L, user), folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(scrap));
            given(tourSpotRepository.findByLocaleAndContentIdIn(AppLocale.KO, List.of("13579"))).willReturn(List.of());

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE);

            assertThat(result.placeScraps().getContent())
                    .extracting(PlaceScrapResponse::placeScrapId, PlaceScrapResponse::placeName, PlaceScrapResponse::placeAddress)
                    .containsExactly(tuple(101L, null, null));
        }

        @Test
        @DisplayName("저장된 장소가 없으면 빈 페이지와 개수 0을 반환하고 장소 조회는 하지 않는다")
        void returnsEmptyPageWhenFolderHasNoScraps() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of());
            given(placeScrapRepository.countByPlaceFolder(folder)).willReturn(0L);

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE);

            assertThat(result.totalScrapCount()).isZero();
            assertThat(result.placeScraps().getContent()).isEmpty();
            assertThat(result.placeScraps().isHasNext()).isFalse();
            verifyNoInteractions(tourSpotRepository);
        }

        @Test
        @DisplayName("스크랩이 여러 건이어도 장소는 IN 조회 1번으로 가져와 각 스크랩에 매칭한다")
        void looksUpAllSpotsInSingleQuery() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            Sticker sticker = sticker(2L, user);
            PlaceScrap first = placeScrap(103L, user, "33333", sticker, folder, Instant.parse("2026-10-03T00:00:00Z"));
            PlaceScrap second = placeScrap(102L, user, "22222", sticker, folder, Instant.parse("2026-10-02T00:00:00Z"));
            PlaceScrap third = placeScrap(101L, user, "11111", sticker, folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, 4)).willReturn(List.of(first, second, third));
            // DB 결과 순서는 스크랩 순서와 다를 수 있고, 일부(22222)는 DB에 없다
            given(tourSpotRepository.findByLocaleAndContentIdIn(AppLocale.KO, List.of("33333", "22222", "11111")))
                    .willReturn(List.of(tourSpot("11111", "장소 1"), tourSpot("33333", "장소 3")));

            PlaceFolderScrapsResponse result = placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, 3);

            assertThat(result.placeScraps().getContent())
                    .extracting(PlaceScrapResponse::placeScrapId, PlaceScrapResponse::placeName)
                    .containsExactly(tuple(103L, "장소 3"), tuple(102L, null), tuple(101L, "장소 1"));
            verify(tourSpotRepository, times(1)).findByLocaleAndContentIdIn(any(), any());
        }

        @Test
        @DisplayName("locale이 null이면 KO 행으로 조회한다")
        void fallsBackToKoWhenLocaleIsNull() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrap scrap = placeScrap(101L, user, "13579", sticker(2L, user), folder, Instant.parse("2026-10-01T00:00:00Z"));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findPageByPlaceFolderId(3L, null, null, SIZE + 1)).willReturn(List.of(scrap));

            placeScrapService.getPlaceScraps(user, 3L, null, null, SIZE);

            verify(tourSpotRepository).findByLocaleAndContentIdIn(AppLocale.KO, List.of("13579"));
        }

        @Test
        @DisplayName("잘못된 커서면 예외를 던지고 폴더/스크랩을 조회하지 않는다")
        void throwsWhenCursorInvalid() {
            AppUser user = appUserWithId(1L, "나그네");

            assertThatThrownBy(() -> placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, "not-a-cursor", SIZE))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT_VALUE));

            verifyNoInteractions(placeFolderRepository, placeScrapRepository, tourSpotRepository);
        }

        @Test
        @DisplayName("존재하지 않는 폴더면 예외를 던지고 스크랩/장소를 조회하지 않는다")
        void throwsWhenPlaceFolderNotFound() {
            AppUser user = appUserWithId(1L, "나그네");
            given(placeFolderRepository.findById(3L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_NOT_FOUND));

            verifyNoInteractions(placeScrapRepository, tourSpotRepository);
        }

        @Test
        @DisplayName("다른 유저 소유 폴더면 예외를 던지고 스크랩/장소를 조회하지 않는다")
        void throwsWhenPlaceFolderNotOwned() {
            AppUser user = appUserWithId(1L, "나그네");
            AppUser otherUser = appUserWithId(2L, "다른유저");
            PlaceFolder folder = placeFolder(3L, otherUser, "남의 폴더", "📍", false);
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));

            assertThatThrownBy(() -> placeScrapService.getPlaceScraps(user, 3L, AppLocale.KO, null, SIZE))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_ACCESS_DENIED));

            verifyNoInteractions(placeScrapRepository, tourSpotRepository);
        }
    }

    @Nested
    @DisplayName("createPlaceScrap")
    class CreatePlaceScrap {

        @Test
        @DisplayName("정상 요청이면 저장 후 스크랩/장소/스티커/폴더 정보를 응답으로 반환한다")
        void createsPlaceScrapAndReturnsSavedInfo() {
            AppUser user = appUserWithId(1L, "나그네");
            Sticker sticker = sticker(2L, user);
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.of(sticker));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.existsByPlaceFolderIdAndTourismContentId(3L, "13579")).willReturn(false);
            given(placeScrapRepository.saveAndFlush(any(PlaceScrap.class))).willAnswer(invocation -> {
                PlaceScrap toSave = invocation.getArgument(0);
                ReflectionTestUtils.setField(toSave, "id", 100L);
                return toSave;
            });

            PlaceScrapCreateResponse result = placeScrapService.createPlaceScrap(user, request);

            assertThat(result.placeScrapId()).isEqualTo(100L);
            assertThat(result.tourismContentId()).isEqualTo("13579");
            assertThat(result.stickerId()).isEqualTo(2L);
            assertThat(result.placeFolderId()).isEqualTo(3L);
        }

        @Test
        @DisplayName("존재하지 않거나 삭제(소프트 삭제 포함)된 스티커면 예외를 던지고 저장하지 않는다")
        void throwsWhenStickerNotFound() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> placeScrapService.createPlaceScrap(user, request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.STICKER_NOT_FOUND));

            verify(placeScrapRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("다른 유저 소유 스티커면 예외를 던지고 저장하지 않는다")
        void throwsWhenStickerNotOwned() {
            AppUser user = appUserWithId(1L, "나그네");
            AppUser otherUser = appUserWithId(2L, "다른유저");
            Sticker sticker = sticker(2L, otherUser);
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.of(sticker));

            assertThatThrownBy(() -> placeScrapService.createPlaceScrap(user, request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.STICKER_ACCESS_DENIED));

            verify(placeFolderRepository, never()).findById(any());
            verify(placeScrapRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("GIPHY 스티커는 소유자가 없어도(공유 스티커) 누구나 사용할 수 있다")
        void allowsAnyUserToUseGiphySticker() {
            AppUser user = appUserWithId(1L, "나그네");
            Sticker sticker = giphySticker(2L);
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.of(sticker));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.existsByPlaceFolderIdAndTourismContentId(3L, "13579")).willReturn(false);
            given(placeScrapRepository.saveAndFlush(any(PlaceScrap.class))).willAnswer(invocation -> {
                PlaceScrap toSave = invocation.getArgument(0);
                ReflectionTestUtils.setField(toSave, "id", 100L);
                return toSave;
            });

            PlaceScrapCreateResponse result = placeScrapService.createPlaceScrap(user, request);

            assertThat(result.stickerId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("존재하지 않는 폴더면 예외를 던지고 저장하지 않는다")
        void throwsWhenPlaceFolderNotFound() {
            AppUser user = appUserWithId(1L, "나그네");
            Sticker sticker = sticker(2L, user);
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.of(sticker));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> placeScrapService.createPlaceScrap(user, request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_NOT_FOUND));

            verify(placeScrapRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("다른 유저 소유 폴더면 예외를 던지고 저장하지 않는다")
        void throwsWhenPlaceFolderNotOwned() {
            AppUser user = appUserWithId(1L, "나그네");
            AppUser otherUser = appUserWithId(2L, "다른유저");
            Sticker sticker = sticker(2L, user);
            PlaceFolder folder = placeFolder(3L, otherUser, "남의 폴더", "📍", false);
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.of(sticker));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));

            assertThatThrownBy(() -> placeScrapService.createPlaceScrap(user, request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_ACCESS_DENIED));

            verify(placeScrapRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("같은 폴더에 이미 저장된 장소면 예외를 던지고 저장하지 않는다")
        void throwsWhenAlreadyScrappedInSameFolder() {
            AppUser user = appUserWithId(1L, "나그네");
            Sticker sticker = sticker(2L, user);
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.of(sticker));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.existsByPlaceFolderIdAndTourismContentId(3L, "13579")).willReturn(true);

            assertThatThrownBy(() -> placeScrapService.createPlaceScrap(user, request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_SCRAP_DUPLICATE));

            verify(placeScrapRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("사전 체크를 통과했더라도 저장 시점에 유니크 제약 위반이 나면 중복 예외로 변환한다")
        void translatesConstraintViolationOnSaveToDuplicateException() {
            AppUser user = appUserWithId(1L, "나그네");
            Sticker sticker = sticker(2L, user);
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            PlaceScrapCreateRequest request = new PlaceScrapCreateRequest("13579", 2L, 3L);
            given(stickerRepository.findByIdAndDeletedFalse(2L)).willReturn(Optional.of(sticker));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.existsByPlaceFolderIdAndTourismContentId(3L, "13579")).willReturn(false);
            willThrow(new DataIntegrityViolationException("duplicate"))
                    .given(placeScrapRepository).saveAndFlush(any(PlaceScrap.class));

            assertThatThrownBy(() -> placeScrapService.createPlaceScrap(user, request))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_SCRAP_DUPLICATE));
        }
    }

    @Nested
    @DisplayName("deletePlaceScraps")
    class DeletePlaceScraps {

        @Test
        @DisplayName("폴더에 담긴 스크랩을 삭제하고 삭제된 ID를 반환한다")
        void deletesScrapsInFolder() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            Sticker sticker = sticker(2L, user);
            List<PlaceScrap> scraps = List.of(
                    placeScrap(101L, user, "11111", sticker, folder),
                    placeScrap(102L, user, "22222", sticker, folder));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findAllByIdInAndPlaceFolder(List.of(101L, 102L), folder)).willReturn(scraps);

            PlaceScrapsDeleteResponse result = placeScrapService.deletePlaceScraps(
                    user, new PlaceScrapsDeleteRequest(3L, List.of(101L, 102L)));

            assertThat(result.placeScrapIds()).containsExactly(101L, 102L);
            verify(placeScrapRepository).deleteAllInBatch(scraps);
        }

        @Test
        @DisplayName("폴더에 없는 ID가 섞여 있으면 예외 없이 건너뛰고 실제로 삭제된 ID만 반환한다")
        void skipsIdsNotInFolder() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            List<PlaceScrap> found = List.of(placeScrap(101L, user, "11111", sticker(2L, user), folder));
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findAllByIdInAndPlaceFolder(List.of(101L, 999L), folder)).willReturn(found);

            PlaceScrapsDeleteResponse result = placeScrapService.deletePlaceScraps(
                    user, new PlaceScrapsDeleteRequest(3L, List.of(101L, 999L)));

            assertThat(result.placeScrapIds()).containsExactly(101L);
            verify(placeScrapRepository).deleteAllInBatch(found);
        }

        @Test
        @DisplayName("삭제할 스크랩이 하나도 없으면 예외 없이 빈 목록을 반환한다")
        void returnsEmptyWhenNothingToDelete() {
            AppUser user = appUserWithId(1L, "나그네");
            PlaceFolder folder = placeFolder(3L, user, "가보고 싶은 곳", "✈️", false);
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));
            given(placeScrapRepository.findAllByIdInAndPlaceFolder(List.of(999L), folder)).willReturn(List.of());

            PlaceScrapsDeleteResponse result = placeScrapService.deletePlaceScraps(
                    user, new PlaceScrapsDeleteRequest(3L, List.of(999L)));

            assertThat(result.placeScrapIds()).isEmpty();
        }

        @Test
        @DisplayName("존재하지 않는 폴더면 예외를 던지고 삭제하지 않는다")
        void throwsWhenPlaceFolderNotFound() {
            AppUser user = appUserWithId(1L, "나그네");
            given(placeFolderRepository.findById(3L)).willReturn(Optional.empty());

            assertThatThrownBy(() -> placeScrapService.deletePlaceScraps(
                    user, new PlaceScrapsDeleteRequest(3L, List.of(101L))))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_NOT_FOUND));

            verifyNoInteractions(placeScrapRepository);
        }

        @Test
        @DisplayName("다른 유저 소유 폴더면 예외를 던지고 삭제하지 않는다")
        void throwsWhenPlaceFolderNotOwned() {
            AppUser user = appUserWithId(1L, "나그네");
            AppUser otherUser = appUserWithId(2L, "다른유저");
            PlaceFolder folder = placeFolder(3L, otherUser, "남의 폴더", "📍", false);
            given(placeFolderRepository.findById(3L)).willReturn(Optional.of(folder));

            assertThatThrownBy(() -> placeScrapService.deletePlaceScraps(
                    user, new PlaceScrapsDeleteRequest(3L, List.of(101L))))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.PLACE_FOLDER_ACCESS_DENIED));

            verifyNoInteractions(placeScrapRepository);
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

    private AppUser appUserWithId(Long id, String nickname) {
        AppUser user = appUser(nickname);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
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

    private PlaceScrap placeScrap(Long id, AppUser user, String tourismContentId, Sticker sticker, PlaceFolder folder) {
        PlaceScrap scrap = PlaceScrap.builder()
                .user(user)
                .tourismContentId(tourismContentId)
                .sticker(sticker)
                .placeFolder(folder)
                .build();
        ReflectionTestUtils.setField(scrap, "id", id);
        return scrap;
    }

    // createdAt은 감사(auditing) 필드라 세터가 없어, 커서 생성 검증용으로만 ReflectionTestUtils로 값을 심는다
    private PlaceScrap placeScrap(Long id, AppUser user, String tourismContentId, Sticker sticker, PlaceFolder folder,
                                  Instant createdAt) {
        PlaceScrap scrap = placeScrap(id, user, tourismContentId, sticker, folder);
        ReflectionTestUtils.setField(scrap, "createdAt", createdAt);
        return scrap;
    }

    private Sticker sticker(Long id, AppUser owner) {
        Sticker sticker = Sticker.builder()
                .name(owner.getNickname() + "의 커스텀 스티커")
                .imageUrl("https://img/" + id + ".png")
                .user(owner)
                .type(StickerType.CUSTOM)
                .build();
        ReflectionTestUtils.setField(sticker, "id", id);
        return sticker;
    }

    private TourSpot tourSpot(String contentId, String title) {
        return tourSpot(contentId, title, null);
    }

    // TourSpot은 JdbcTemplate upsert로만 생성되어 생성자/빌더가 없으므로 리플렉션으로 만든다
    private TourSpot tourSpot(String contentId, String title, String address) {
        TourSpot spot = BeanUtils.instantiateClass(TourSpot.class);
        ReflectionTestUtils.setField(spot, "contentId", contentId);
        ReflectionTestUtils.setField(spot, "contentType", ContentType.TOURIST_ATTRACTION);
        ReflectionTestUtils.setField(spot, "title", title);
        ReflectionTestUtils.setField(spot, "address", address);
        return spot;
    }

    private Sticker giphySticker(Long id) {
        Sticker sticker = Sticker.builder()
                .name("GIPHY STICKER")
                .imageUrl("https://media.giphy.com/" + id + ".gif")
                .type(StickerType.GIPHY)
                .giphyId("giphy-" + id)
                .build();
        ReflectionTestUtils.setField(sticker, "id", id);
        return sticker;
    }
}
