package com.maggu.maggu.map.repository;

import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.map.entity.TourSpot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TourSpotRepository extends JpaRepository<TourSpot, Long>, TourSpotRepositoryCustom {
    boolean existsByLocale(AppLocale locale);
}
