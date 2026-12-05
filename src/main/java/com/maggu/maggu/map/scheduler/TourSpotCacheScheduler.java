package com.maggu.maggu.map.scheduler;

import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.global.exception.BusinessException;
import com.maggu.maggu.map.cache.TourSpotCache;
import com.maggu.maggu.map.client.AreaSpotResult;
import com.maggu.maggu.map.client.TourApiClient;
import com.maggu.maggu.map.client.TourServiceArea;
import com.maggu.maggu.map.repository.TourSpotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Slf4j
@Component
@RequiredArgsConstructor
@Profile("!test")
public class TourSpotCacheScheduler {

    private final TourApiClient tourApiClient;
    private final TourSpotCache tourSpotCache;
    private final TourSpotRepository tourSpotRepository;

    @EventListener(ApplicationReadyEvent.class)
    @Order(1)
    public void init() {
        for (AppLocale locale : AppLocale.values()) {
            init(locale);
        }
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Seoul")
    public void refreshAt3Am() {
        for (AppLocale locale : AppLocale.values()) {
            refresh(locale);
        }
    }

    // ---------- private methods ----------

    private void init(AppLocale locale) {
        if (!tourSpotCache.isEmpty(locale)) {
            log.info("[MAP] TourSpotCache에 이미 값 있음, locale={}", locale);
            return;
        }
        refresh(locale);
    }

    private void refresh(AppLocale locale) {
        Instant syncedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        boolean allComplete = true;

        for (TourServiceArea area : TourServiceArea.values()) {
            try {
                AreaSpotResult result = tourApiClient.findAllByArea(area, locale);
                tourSpotCache.putAll(locale, result.items());
                tourSpotRepository.upsertAll(locale, result.items(), syncedAt);
                log.info("[MAP] DB UPSERT SUCCESS: 언어={}, 지역={}, 적재 건수={}건", locale, area.getKoName(), result.items().size());

                if (!result.complete()) {
                    allComplete = false;
                }
            } catch (BusinessException | DataAccessException e) {
                allComplete = false;
                log.error("[MAP] 지역 동기화 실패: 언어={}, 지역={}", locale, area.getKoName(), e);
            }
        }

        try {
            if (allComplete) {
                int deleted = tourSpotRepository.deleteSyncedBefore(locale, syncedAt);
                log.info("[MAP] DB DELETE SUCCESS: 언어={}, 삭제 건수={}건", locale, deleted);
            } else {
                log.warn("[MAP] 실패/미완료 지역이 있어서 삭제 건너뜀(내일 다시시도): 언어={}", locale);
            }
        } catch (DataAccessException e) {
            log.error("[MAP] 오래된 행 삭제 실패: 언어={}", locale, e);
        }
    }
}
