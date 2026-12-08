package com.maggu.maggu.map.repository;

import com.maggu.maggu.global.config.PostgisContainerConfig;
import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.map.client.ContentType;
import com.maggu.maggu.map.client.TourSpotItem;
import com.maggu.maggu.map.entity.TourSpot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Limit;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/*
 * upsert/delete는 JdbcTemplate으로 실행되어 영속성 컨텍스트를 거치지 않는다.
 * 그래서 JPA로 다시 읽기 전에 em.clear()로 1차 캐시를 비워야 DB의 실제 값을 본다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgisContainerConfig.class)
class TourSpotRepositoryTest {

    // timestamp(6) 정밀도(마이크로초)에 맞춘 값 — 저장 후 그대로 비교할 수 있다
    private static final Instant FIRST_SYNC = Instant.parse("2026-12-01T18:00:00Z");
    private static final Instant SECOND_SYNC = Instant.parse("2026-12-02T18:00:00Z");

    @Autowired
    private TestEntityManager em;

    @Autowired
    private TourSpotRepository tourSpotRepository;

    @Nested
    @DisplayName("upsertAll")
    class UpsertAll {

        @Test
        @DisplayName("새 항목은 INSERT되고 모든 필드가 매핑된다")
        void insertsNewSpots() {
            TourSpotItem item = item("126508", ContentType.TOURIST_ATTRACTION, "경복궁",
                    "서울특별시 종로구 사직로 161", 126.9770, 37.5796);

            tourSpotRepository.upsertAll(AppLocale.KO, List.of(item), FIRST_SYNC);
            em.clear();

            TourSpot saved = findSpot(AppLocale.KO, "126508");
            assertThat(saved.getContentType()).isEqualTo(ContentType.TOURIST_ATTRACTION);
            assertThat(saved.getTitle()).isEqualTo("경복궁");
            assertThat(saved.getAddress()).isEqualTo("서울특별시 종로구 사직로 161");
            // x = 경도(mapX), y = 위도(mapY)
            assertThat(saved.getLocation().getX()).isEqualTo(126.9770);
            assertThat(saved.getLocation().getY()).isEqualTo(37.5796);
            assertThat(saved.getLocation().getSRID()).isEqualTo(4326);
            assertThat(saved.getSyncedAt()).isEqualTo(FIRST_SYNC);
            assertThat(saved.getCreatedAt()).isNotNull();
        }

        @Test
        @DisplayName("이미 있는 (locale, contentId)는 새 값으로 UPDATE되고 행 수와 id는 그대로다")
        void updatesExistingSpot() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    item("126508", ContentType.TOURIST_ATTRACTION, "경복궁", "옛 주소", 126.9770, 37.5796)
            ), FIRST_SYNC);
            em.clear();
            Long originalId = findSpot(AppLocale.KO, "126508").getId();

            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    item("126508", ContentType.CULTURAL_FACILITY, "경복궁(수정)", "새 주소", 126.9999, 37.5999)
            ), SECOND_SYNC);
            em.clear();

            assertThat(tourSpotRepository.count()).isEqualTo(1);
            TourSpot updated = findSpot(AppLocale.KO, "126508");
            assertThat(updated.getId()).isEqualTo(originalId);
            assertThat(updated.getContentType()).isEqualTo(ContentType.CULTURAL_FACILITY);
            assertThat(updated.getTitle()).isEqualTo("경복궁(수정)");
            assertThat(updated.getAddress()).isEqualTo("새 주소");
            assertThat(updated.getLocation().getX()).isEqualTo(126.9999);
            assertThat(updated.getLocation().getY()).isEqualTo(37.5999);
        }

        @Test
        @DisplayName("UPDATE되어도 created_at은 유지되고 synced_at만 갱신된다")
        void keepsCreatedAtAndRefreshesSyncedAt() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("126508")), FIRST_SYNC);
            em.clear();
            Instant originalCreatedAt = findSpot(AppLocale.KO, "126508").getCreatedAt();

            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("126508")), SECOND_SYNC);
            em.clear();

            TourSpot updated = findSpot(AppLocale.KO, "126508");
            assertThat(updated.getCreatedAt()).isEqualTo(originalCreatedAt);
            assertThat(updated.getSyncedAt()).isEqualTo(SECOND_SYNC);
        }

        @Test
        @DisplayName("같은 contentId라도 locale이 다르면 별도 행으로 저장된다")
        void separatesRowsByLocale() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("100")), FIRST_SYNC);
            tourSpotRepository.upsertAll(AppLocale.EN, List.of(itemOf("100")), FIRST_SYNC);
            em.clear();

            assertThat(tourSpotRepository.count()).isEqualTo(2);
        }

        @Test
        @DisplayName("address가 null이어도 저장된다")
        void allowsNullAddress() {
            TourSpotItem item = item("126508", ContentType.TOURIST_ATTRACTION, "경복궁", null, 126.9770, 37.5796);

            tourSpotRepository.upsertAll(AppLocale.KO, List.of(item), FIRST_SYNC);
            em.clear();

            assertThat(findSpot(AppLocale.KO, "126508").getAddress()).isNull();
        }

        @Test
        @DisplayName("빈 리스트면 예외 없이 아무것도 바뀌지 않는다")
        void doesNothingForEmptyList() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(), FIRST_SYNC);
            em.clear();

            assertThat(tourSpotRepository.count()).isZero();
        }
    }

    @Nested
    @DisplayName("deleteSyncedBefore")
    class DeleteSyncedBefore {

        @Test
        @DisplayName("해당 locale에서 synced_at이 cutoff보다 이전인 행만 삭제하고 삭제 건수를 반환한다")
        void deletesOnlyRowsSyncedBeforeCutoff() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("old-1"), itemOf("old-2")), FIRST_SYNC);
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("fresh")), SECOND_SYNC);

            int deleted = tourSpotRepository.deleteSyncedBefore(AppLocale.KO, SECOND_SYNC);
            em.clear();

            assertThat(deleted).isEqualTo(2);
            assertThat(tourSpotRepository.findAll())
                    .extracting(TourSpot::getContentId)
                    .containsExactly("fresh");
        }

        @Test
        @DisplayName("다른 locale의 오래된 행은 삭제하지 않는다")
        void keepsOtherLocaleRows() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("ko-old")), FIRST_SYNC);
            tourSpotRepository.upsertAll(AppLocale.EN, List.of(itemOf("en-old")), FIRST_SYNC);

            int deleted = tourSpotRepository.deleteSyncedBefore(AppLocale.KO, SECOND_SYNC);
            em.clear();

            assertThat(deleted).isEqualTo(1);
            assertThat(tourSpotRepository.findAll())
                    .extracting(TourSpot::getLocale, TourSpot::getContentId)
                    .containsExactly(tuple(AppLocale.EN, "en-old"));
        }
    }

    @Nested
    @DisplayName("existsByLocale")
    class ExistsByLocale {

        @Test
        @DisplayName("그 locale의 행이 있으면 true, 없으면 false이고 다른 locale과 섞이지 않는다")
        void checksPerLocale() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("126508")), FIRST_SYNC);
            em.clear();

            assertThat(tourSpotRepository.existsByLocale(AppLocale.KO)).isTrue();
            assertThat(tourSpotRepository.existsByLocale(AppLocale.EN)).isFalse();
        }
    }

    @Nested
    @DisplayName("findInBbox")
    class FindInBbox {

        // 서울 시청 주변 bbox: 경도 126.9~127.0, 위도 37.5~37.6
        private static final double MIN_LNG = 126.9;
        private static final double MIN_LAT = 37.5;
        private static final double MAX_LNG = 127.0;
        private static final double MAX_LAT = 37.6;

        @Test
        @DisplayName("bbox 안의 스팟만 반환하고 밖의 스팟은 제외한다")
        void returnsOnlySpotsInsideBbox() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    itemAt("inside", 126.95, 37.55),
                    itemAt("east-outside", 127.05, 37.55),   // 경도만 벗어남
                    itemAt("north-outside", 126.95, 37.65)   // 위도만 벗어남
            ), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findInBbox("KO", MIN_LNG, MIN_LAT, MAX_LNG, MAX_LAT);

            assertThat(result).extracting(TourSpot::getContentId).containsExactly("inside");
        }

        @Test
        @DisplayName("bbox 경계 위에 정확히 놓인 스팟도 포함한다(이전 캐시 구현의 <= 비교와 동일)")
        void includesSpotsOnBoundary() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    itemAt("min-corner", MIN_LNG, MIN_LAT),
                    itemAt("max-corner", MAX_LNG, MAX_LAT)
            ), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findInBbox("KO", MIN_LNG, MIN_LAT, MAX_LNG, MAX_LAT);

            assertThat(result).extracting(TourSpot::getContentId)
                    .containsExactlyInAnyOrder("min-corner", "max-corner");
        }

        @Test
        @DisplayName("요청한 locale의 행만 반환한다")
        void returnsOnlyRequestedLocale() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemAt("ko-spot", 126.95, 37.55)), FIRST_SYNC);
            tourSpotRepository.upsertAll(AppLocale.EN, List.of(itemAt("en-spot", 126.95, 37.55)), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findInBbox("EN", MIN_LNG, MIN_LAT, MAX_LNG, MAX_LAT);

            assertThat(result).extracting(TourSpot::getLocale, TourSpot::getContentId)
                    .containsExactly(tuple(AppLocale.EN, "en-spot"));
        }

        @Test
        @DisplayName("경도/위도를 뒤바꿔 저장하지 않는다 — x=경도, y=위도 기준으로 매칭된다")
        void matchesByLngAsXAndLatAsY() {
            // 경도/위도가 뒤바뀌어 저장되면 (37.55, 126.95)가 되어 bbox에 걸리지 않는다
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemAt("126508", 126.95, 37.55)), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findInBbox("KO", MIN_LNG, MIN_LAT, MAX_LNG, MAX_LAT);

            assertThat(result).singleElement().satisfies(spot -> {
                assertThat(spot.getLocation().getX()).isEqualTo(126.95);
                assertThat(spot.getLocation().getY()).isEqualTo(37.55);
            });
        }

        @Test
        @DisplayName("bbox 안에 스팟이 없으면 빈 리스트를 반환한다")
        void returnsEmptyWhenNoSpotInBbox() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemAt("far", 129.0, 35.1)), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findInBbox("KO", MIN_LNG, MIN_LAT, MAX_LNG, MAX_LAT);

            assertThat(result).isEmpty();
        }

        private TourSpotItem itemAt(String contentId, double mapX, double mapY) {
            return item(contentId, ContentType.TOURIST_ATTRACTION, "장소 " + contentId, "주소", mapX, mapY);
        }
    }

    @Nested
    @DisplayName("findByLocaleAndTitleContainingIgnoreCase")
    class FindByTitleKeyword {

        @Test
        @DisplayName("제목의 앞/중간/끝 어디에 키워드가 있어도 매칭하고, 없는 제목은 제외한다")
        void matchesKeywordAnywhereInTitle() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    titled("1", "경복궁"),
                    titled("2", "국립고궁박물관(경복궁 내)"),
                    titled("3", "덕수궁"),
                    titled("4", "남산타워")
            ), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndTitleContainingIgnoreCase(
                    AppLocale.KO, "궁", Limit.of(10));

            assertThat(result).extracting(TourSpot::getContentId)
                    .containsExactlyInAnyOrder("1", "2", "3");
        }

        @Test
        @DisplayName("대소문자를 구분하지 않는다")
        void ignoresCase() {
            tourSpotRepository.upsertAll(AppLocale.EN, List.of(titled("264337", "Gyeongbokgung Palace")), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndTitleContainingIgnoreCase(
                    AppLocale.EN, "gyeongBOK", Limit.of(10));

            assertThat(result).extracting(TourSpot::getContentId).containsExactly("264337");
        }

        @Test
        @DisplayName("요청한 locale의 행만 반환한다")
        void returnsOnlyRequestedLocale() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(titled("ko-1", "Seoul Tower")), FIRST_SYNC);
            tourSpotRepository.upsertAll(AppLocale.EN, List.of(titled("en-1", "Seoul Tower")), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndTitleContainingIgnoreCase(
                    AppLocale.EN, "Seoul", Limit.of(10));

            assertThat(result).extracting(TourSpot::getLocale, TourSpot::getContentId)
                    .containsExactly(tuple(AppLocale.EN, "en-1"));
        }

        @Test
        @DisplayName("Limit 개수까지만 반환한다")
        void respectsLimit() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    titled("1", "해운대 1"), titled("2", "해운대 2"), titled("3", "해운대 3")
            ), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndTitleContainingIgnoreCase(
                    AppLocale.KO, "해운대", Limit.of(2));

            assertThat(result).hasSize(2);
        }

        @Test
        @DisplayName("키워드의 %와 _는 와일드카드가 아니라 문자 그대로 매칭한다")
        void escapesLikeWildcards() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    titled("1", "100% 한우"),
                    titled("2", "경복궁")
            ), FIRST_SYNC);
            em.clear();

            assertThat(tourSpotRepository.findByLocaleAndTitleContainingIgnoreCase(AppLocale.KO, "%", Limit.of(10)))
                    .extracting(TourSpot::getContentId).containsExactly("1");
            assertThat(tourSpotRepository.findByLocaleAndTitleContainingIgnoreCase(AppLocale.KO, "_", Limit.of(10)))
                    .isEmpty();
        }

        @Test
        @DisplayName("매칭되는 제목이 없으면 빈 리스트를 반환한다")
        void returnsEmptyWhenNoMatch() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(titled("1", "경복궁")), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndTitleContainingIgnoreCase(
                    AppLocale.KO, "해운대", Limit.of(10));

            assertThat(result).isEmpty();
        }

        private TourSpotItem titled(String contentId, String title) {
            return item(contentId, ContentType.TOURIST_ATTRACTION, title, "주소", 126.9770, 37.5796);
        }
    }

    @Nested
    @DisplayName("findByLocaleAndContentIdIn")
    class FindByContentIdIn {

        @Test
        @DisplayName("요청한 contentId들 중 그 locale에 있는 행만 반환하고, 없는 ID는 빠진다")
        void returnsExistingSpotsForRequestedIds() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("1"), itemOf("2"), itemOf("3")), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndContentIdIn(
                    AppLocale.KO, List.of("1", "3", "999"));

            assertThat(result).extracting(TourSpot::getContentId).containsExactlyInAnyOrder("1", "3");
        }

        @Test
        @DisplayName("같은 contentId라도 다른 locale의 행은 반환하지 않는다")
        void returnsOnlyRequestedLocale() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(itemOf("100")), FIRST_SYNC);
            tourSpotRepository.upsertAll(AppLocale.EN, List.of(itemOf("100")), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndContentIdIn(AppLocale.EN, List.of("100"));

            assertThat(result).extracting(TourSpot::getLocale, TourSpot::getContentId)
                    .containsExactly(tuple(AppLocale.EN, "100"));
        }
    }

    @Nested
    @DisplayName("findByLocaleAndContentTypeAndContentIdIn")
    class FindByContentTypeAndContentIdIn {

        @Test
        @DisplayName("요청한 contentId들 중 contentType이 일치하는 행만 반환한다")
        void returnsOnlyMatchingContentType() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    item("1", ContentType.RESTAURANT, "식당", "주소", 126.9770, 37.5796),
                    item("2", ContentType.ACCOMMODATION, "호텔", "주소", 126.9770, 37.5796),
                    item("3", ContentType.RESTAURANT, "카페", "주소", 126.9770, 37.5796)), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndContentTypeAndContentIdIn(
                    AppLocale.KO, ContentType.RESTAURANT, List.of("1", "2", "3"));

            assertThat(result).extracting(TourSpot::getContentId).containsExactlyInAnyOrder("1", "3");
        }

        @Test
        @DisplayName("contentType이 일치해도 요청한 contentId 목록에 없는 행은 반환하지 않는다")
        void excludesSpotsNotInRequestedIds() {
            tourSpotRepository.upsertAll(AppLocale.KO, List.of(
                    item("1", ContentType.RESTAURANT, "식당", "주소", 126.9770, 37.5796),
                    item("2", ContentType.RESTAURANT, "식당2", "주소", 126.9770, 37.5796)), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndContentTypeAndContentIdIn(
                    AppLocale.KO, ContentType.RESTAURANT, List.of("1", "999"));

            assertThat(result).extracting(TourSpot::getContentId).containsExactly("1");
        }

        @Test
        @DisplayName("같은 contentId·contentType이라도 다른 locale의 행은 반환하지 않는다")
        void returnsOnlyRequestedLocale() {
            tourSpotRepository.upsertAll(AppLocale.EN, List.of(
                    item("1", ContentType.RESTAURANT, "Restaurant", "address", 126.9770, 37.5796)), FIRST_SYNC);
            em.clear();

            List<TourSpot> result = tourSpotRepository.findByLocaleAndContentTypeAndContentIdIn(
                    AppLocale.KO, ContentType.RESTAURANT, List.of("1"));

            assertThat(result).isEmpty();
        }
    }

    private TourSpot findSpot(AppLocale locale, String contentId) {
        return tourSpotRepository.findAll().stream()
                .filter(spot -> spot.getLocale() == locale && spot.getContentId().equals(contentId))
                .findFirst()
                .orElseThrow();
    }

    private TourSpotItem itemOf(String contentId) {
        return item(contentId, ContentType.TOURIST_ATTRACTION, "장소 " + contentId, "주소", 126.9770, 37.5796);
    }

    private TourSpotItem item(String contentId, ContentType contentType, String title, String address,
                              double mapX, double mapY) {
        return TourSpotItem.builder()
                .contentId(contentId)
                .contentType(contentType)
                .title(title)
                .address(address)
                .mapX(mapX)
                .mapY(mapY)
                .build();
    }
}
