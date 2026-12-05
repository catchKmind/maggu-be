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
