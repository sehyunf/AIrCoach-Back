package com.app.aircoachback.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 즐겨찾기 측정소 엔티티 (FAVORITE_LOCATION 테이블에 매핑).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "FAVORITE_LOCATION")
@SequenceGenerator(
        name = "seq_favorite_location_gen",
        sequenceName = "SEQ_FAVORITE_LOCATION",
        allocationSize = 1
)
public class FavoriteLocation extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_favorite_location_gen")
    @Column(name = "location_id")
    private Long locationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "place_name", nullable = false)
    private String placeName;

    @Column(name = "station_name", nullable = false)
    private String stationName;

    @Builder
    public FavoriteLocation(User user, String placeName, String stationName) {
        this.user = user;
        this.placeName = placeName;
        this.stationName = stationName;
    }
}
