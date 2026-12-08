package com.maggu.maggu.map.repository;

import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.map.client.ContentType;
import com.maggu.maggu.map.entity.TourSpot;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface TourSpotRepository extends JpaRepository<TourSpot, Long>, TourSpotRepositoryCustom {
    boolean existsByLocale(AppLocale locale);

    @Query(value = """
            SELECT * FROM tour_spot t
            WHERE t.locale = :locale
            AND t.location && ST_MakeEnvelope(:minLng, :minLat, :maxLng, :maxLat, 4326)
            """, nativeQuery = true)
    List<TourSpot> findInBbox(@Param("locale") String locale,
                              @Param("minLng") double minLng,
                              @Param("minLat") double minLat,
                              @Param("maxLng") double maxLng,
                              @Param("maxLat") double maxLat);

    List<TourSpot> findByLocaleAndTitleContainingIgnoreCase(AppLocale locale, String keyword, Limit limit);

    List<TourSpot> findByLocaleAndContentIdIn(AppLocale locale, Collection<String> contentIds);

    List<TourSpot> findByLocaleAndContentTypeAndContentIdIn(AppLocale locale,
                                                            ContentType contentType,
                                                            Collection<String> contentIds);
}
