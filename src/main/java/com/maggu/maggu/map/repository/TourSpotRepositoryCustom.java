package com.maggu.maggu.map.repository;

import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.map.client.TourSpotItem;

import java.time.Instant;
import java.util.List;

/* JDBC 관련 메서드 선언 */
public interface TourSpotRepositoryCustom {
    void upsertAll(AppLocale locale, List<TourSpotItem> items, Instant syncedAt);

    int deleteSyncedBefore(AppLocale locale, Instant cutoff);
}
