package com.maggu.maggu.map.repository;

import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.map.client.TourSpotItem;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@RequiredArgsConstructor
public class TourSpotRepositoryCustomImpl implements TourSpotRepositoryCustom {
    private static final int BATCH_SIZE = 1000;
    private static final String UPSERT_SQL = """
            INSERT INTO tour_spot (locale, tourism_content_id, content_type, title, address, location, synced_at, created_at)
            VALUES (?, ?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326), ?, ?)
            ON CONFLICT (locale, tourism_content_id) DO UPDATE SET
            content_type = EXCLUDED.content_type,
            title = EXCLUDED.title,
            address = EXCLUDED.address,
            location = EXCLUDED.location,
            synced_at = EXCLUDED.synced_at
            """;
    private static final String DELETE_SQL = """
            DELETE FROM tour_spot WHERE locale = ? AND synced_at < ?
            """;

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void upsertAll(AppLocale locale, List<TourSpotItem> items, Instant syncedAt) {
        jdbcTemplate.batchUpdate(UPSERT_SQL, items, BATCH_SIZE, (ps, item) -> {
            ps.setString(1, locale.name());
            ps.setString(2, item.contentId());
            ps.setString(3, item.contentType().name());
            ps.setString(4, item.title());
            ps.setString(5, item.address());
            ps.setDouble(6, item.mapX());
            ps.setDouble(7, item.mapY());
            ps.setTimestamp(8, Timestamp.from(syncedAt));
            ps.setTimestamp(9, Timestamp.from(syncedAt));
        });
    }

    @Override
    public int deleteSyncedBefore(AppLocale locale, Instant cutoff) {
        return jdbcTemplate.update(DELETE_SQL, locale.name(), Timestamp.from(cutoff));
    }
}
