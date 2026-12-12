package com.maggu.maggu.map.entity;

import com.maggu.maggu.global.entity.BaseCreatedAtEntity;
import com.maggu.maggu.global.entity.enums.AppLocale;
import com.maggu.maggu.map.client.ContentType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.locationtech.jts.geom.Point;

import java.time.Instant;

@Entity
@Table(
        name = "tour_spot",
        uniqueConstraints = @UniqueConstraint(name = "uq_tour_spot_locale_content",
                columnNames = {"locale", "tourism_content_id"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TourSpot extends BaseCreatedAtEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AppLocale locale;

    @Column(name = "tourism_content_id", nullable = false, length = 50)
    private String contentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ContentType contentType;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(length = 500)
    private String address;

    @Column(nullable = false, columnDefinition = "geometry(Point,4326)")
    private Point location;

    @Column(nullable = false)
    private Instant syncedAt;
}
