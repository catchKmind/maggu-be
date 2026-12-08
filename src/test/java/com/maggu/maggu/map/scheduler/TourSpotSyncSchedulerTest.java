package com.maggu.maggu.map.scheduler;

import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.global.exception.BusinessException;
import com.maggu.maggu.global.exception.ErrorCode;
import com.maggu.maggu.map.client.AreaSpotResult;
import com.maggu.maggu.map.client.ContentType;
import com.maggu.maggu.map.client.TourApiClient;
import com.maggu.maggu.map.client.TourServiceArea;
import com.maggu.maggu.map.client.TourSpotItem;
import com.maggu.maggu.map.repository.TourSpotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/*
 * 지역 수는 TourServiceArea에 활성화된 상수 수에 따라 달라진다(현재 서울 1개 — #129 임시 조치).
 * 그래서 특정 지역 이름에 기대지 않고 AREAS / AREA_COUNT 기준으로 작성했다.
 * 지역이 다시 늘어나면 같은 테스트가 그대로 여러 지역을 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class TourSpotSyncSchedulerTest {

    private static final TourServiceArea[] AREAS = TourServiceArea.values();
    private static final int AREA_COUNT = AREAS.length;
    private static final TourServiceArea FIRST_AREA = AREAS[0];

    @Mock
    private TourApiClient tourApiClient;

    @Mock
    private TourSpotRepository tourSpotRepository;

    private TourSpotSyncScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new TourSpotSyncScheduler(tourApiClient, tourSpotRepository);
    }

    @Nested
    @DisplayName("syncOnStartup - 앱 기동 시 동기화")
    class SyncOnStartup {

        @Test
        @DisplayName("tour_spot에 행이 없으면 모든 언어 × 모든 지역을 조회해 DB에 적재한다")
        void syncsAllLocalesAndAreasWhenTableIsEmpty() {
            given(tourSpotRepository.existsByLocale(AppLocale.KO)).willReturn(false);
            given(tourSpotRepository.existsByLocale(AppLocale.EN)).willReturn(false);
            givenAllAreasSucceed(AppLocale.KO);
            givenAllAreasSucceed(AppLocale.EN);

            scheduler.syncOnStartup();

            verify(tourSpotRepository, times(AREA_COUNT)).upsertAll(eq(AppLocale.KO), anyList(), any());
            verify(tourSpotRepository, times(AREA_COUNT)).upsertAll(eq(AppLocale.EN), anyList(), any());
            verify(tourSpotRepository).deleteSyncedBefore(eq(AppLocale.KO), any());
            verify(tourSpotRepository).deleteSyncedBefore(eq(AppLocale.EN), any());
        }

        @Test
        @DisplayName("행이 이미 있는 언어는 TourAPI 호출도 DB 동기화도 하지 않고, 비어 있는 언어만 동기화한다")
        void skipsLocaleThatAlreadyHasRows() {
            given(tourSpotRepository.existsByLocale(AppLocale.KO)).willReturn(true);
            given(tourSpotRepository.existsByLocale(AppLocale.EN)).willReturn(false);
            givenAllAreasSucceed(AppLocale.EN);

            scheduler.syncOnStartup();

            verify(tourApiClient, never()).findAllByArea(any(), eq(AppLocale.KO));
            verify(tourSpotRepository, never()).upsertAll(eq(AppLocale.KO), anyList(), any());
            verify(tourSpotRepository, never()).deleteSyncedBefore(eq(AppLocale.KO), any());
            verify(tourSpotRepository, times(AREA_COUNT)).upsertAll(eq(AppLocale.EN), anyList(), any());
            verify(tourSpotRepository).deleteSyncedBefore(eq(AppLocale.EN), any());
        }

        @Test
        @DisplayName("모든 언어에 행이 있으면 TourAPI를 전혀 호출하지 않는다(재시작마다 쿼터를 쓰지 않는다)")
        void doesNotCallTourApiWhenAllLocalesHaveRows() {
            given(tourSpotRepository.existsByLocale(AppLocale.KO)).willReturn(true);
            given(tourSpotRepository.existsByLocale(AppLocale.EN)).willReturn(true);

            scheduler.syncOnStartup();

            verifyNoInteractions(tourApiClient);
            verify(tourSpotRepository, never()).upsertAll(any(), anyList(), any());
            verify(tourSpotRepository, never()).deleteSyncedBefore(any(), any());
        }
    }

    @Nested
    @DisplayName("syncAt3Am - 매일 새벽 3시 배치")
    class SyncAt3Am {

        @Test
        @DisplayName("행 존재 여부를 확인하지 않고 모든 언어 × 모든 지역을 다시 조회한다")
        void syncsAllLocalesWithoutCheckingExistingRows() {
            givenAllAreasSucceed(AppLocale.KO);
            givenAllAreasSucceed(AppLocale.EN);

            scheduler.syncAt3Am();

            verify(tourSpotRepository, never()).existsByLocale(any());
            verify(tourApiClient, times(AREA_COUNT)).findAllByArea(any(), eq(AppLocale.KO));
            verify(tourApiClient, times(AREA_COUNT)).findAllByArea(any(), eq(AppLocale.EN));
        }

        @Test
        @DisplayName("모든 지역이 완료되면 모든 지역을 upsert한 뒤, 같은 기준 시각으로 delete를 한 번 호출한다")
        void deletesOnceWithSameSyncedAtWhenAllAreasComplete() {
            givenAllAreasSucceed(AppLocale.KO);
            givenAllAreasSucceed(AppLocale.EN);

            scheduler.syncAt3Am();

            ArgumentCaptor<Instant> syncedAtCaptor = ArgumentCaptor.forClass(Instant.class);
            InOrder inOrder = inOrder(tourSpotRepository);
            inOrder.verify(tourSpotRepository, times(AREA_COUNT))
                    .upsertAll(eq(AppLocale.KO), anyList(), syncedAtCaptor.capture());
            inOrder.verify(tourSpotRepository).deleteSyncedBefore(AppLocale.KO, syncedAtCaptor.getValue());

            // 모든 지역의 upsert가 같은 기준 시각을 썼다
            assertThat(syncedAtCaptor.getAllValues()).containsOnly(syncedAtCaptor.getValue());
            // DB timestamp(6) 정밀도에 맞춰 마이크로초로 잘려 있다
            assertThat(syncedAtCaptor.getValue().getNano() % 1_000).isZero();
        }

        @Test
        @DisplayName("결과가 잘린(complete=false) 지역이 있으면 받은 항목은 적재하지만 delete는 하지 않는다")
        void skipsDeleteWhenAnyAreaIsIncomplete() {
            givenAllAreasSucceed(AppLocale.KO);
            given(tourApiClient.findAllByArea(FIRST_AREA, AppLocale.KO))
                    .willReturn(new AreaSpotResult(List.of(spot("KO-PARTIAL")), false));
            givenAllAreasSucceed(AppLocale.EN);

            scheduler.syncAt3Am();

            verify(tourSpotRepository).upsertAll(eq(AppLocale.KO), eq(List.of(spot("KO-PARTIAL"))), any());
            verify(tourSpotRepository, times(AREA_COUNT)).upsertAll(eq(AppLocale.KO), anyList(), any());
            verify(tourSpotRepository, never()).deleteSyncedBefore(eq(AppLocale.KO), any());
        }

        @Test
        @DisplayName("TourAPI 호출이 실패한 지역이 있으면 나머지 지역은 계속 처리하고 delete는 하지 않는다")
        void continuesOtherAreasAndSkipsDeleteWhenTourApiFails() {
            givenAllAreasSucceed(AppLocale.KO);
            given(tourApiClient.findAllByArea(FIRST_AREA, AppLocale.KO))
                    .willThrow(new BusinessException(ErrorCode.TOURISM_API_QUOTA_EXCEEDED));
            givenAllAreasSucceed(AppLocale.EN);

            assertThatCode(() -> scheduler.syncAt3Am()).doesNotThrowAnyException();

            verify(tourSpotRepository, times(AREA_COUNT - 1)).upsertAll(eq(AppLocale.KO), anyList(), any());
            verify(tourSpotRepository, never()).deleteSyncedBefore(eq(AppLocale.KO), any());
        }

        @Test
        @DisplayName("upsert가 DB 오류로 실패한 지역이 있으면 예외를 전파하지 않고 delete는 하지 않는다")
        void skipsDeleteWhenUpsertFails() {
            givenAllAreasSucceed(AppLocale.KO);
            givenAllAreasSucceed(AppLocale.EN);
            willThrow(new DataAccessResourceFailureException("db down"))
                    .given(tourSpotRepository).upsertAll(eq(AppLocale.KO), anyList(), any());

            assertThatCode(() -> scheduler.syncAt3Am()).doesNotThrowAnyException();

            verify(tourSpotRepository, never()).deleteSyncedBefore(eq(AppLocale.KO), any());
        }

        @Test
        @DisplayName("한 언어가 실패해도 다른 언어의 delete 판단에는 영향을 주지 않는다")
        void judgesDeletePerLocale() {
            givenAllAreasSucceed(AppLocale.KO);
            given(tourApiClient.findAllByArea(FIRST_AREA, AppLocale.KO))
                    .willThrow(new BusinessException(ErrorCode.TOURISM_API_QUOTA_EXCEEDED));
            givenAllAreasSucceed(AppLocale.EN);

            scheduler.syncAt3Am();

            verify(tourSpotRepository, never()).deleteSyncedBefore(eq(AppLocale.KO), any());
            verify(tourSpotRepository).deleteSyncedBefore(eq(AppLocale.EN), any());
        }

        @Test
        @DisplayName("delete가 DB 오류로 실패해도 예외를 전파하지 않고 다음 언어를 계속 동기화한다")
        void continuesNextLocaleWhenDeleteFails() {
            givenAllAreasSucceed(AppLocale.KO);
            givenAllAreasSucceed(AppLocale.EN);
            given(tourSpotRepository.deleteSyncedBefore(eq(AppLocale.KO), any()))
                    .willThrow(new DataAccessResourceFailureException("db down"));

            assertThatCode(() -> scheduler.syncAt3Am()).doesNotThrowAnyException();

            verify(tourSpotRepository, times(AREA_COUNT)).upsertAll(eq(AppLocale.EN), anyList(), any());
            verify(tourSpotRepository).deleteSyncedBefore(eq(AppLocale.EN), any());
        }
    }

    // 모든 지역이 지역마다 다른 장소 1건을 complete=true로 돌려준다
    private void givenAllAreasSucceed(AppLocale locale) {
        for (TourServiceArea area : AREAS) {
            given(tourApiClient.findAllByArea(area, locale))
                    .willReturn(new AreaSpotResult(List.of(spot(locale + "-" + area.name())), true));
        }
    }

    private TourSpotItem spot(String contentId) {
        return new TourSpotItem(contentId, ContentType.TOURIST_ATTRACTION, "장소 " + contentId, null, 126.9770, 37.5796);
    }
}
