package com.app.aircoachback.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 사용자 엔티티 (Oracle 예약어 USER 충돌 방지를 위해 TB_USER 테이블에 매핑).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "TB_USER")
@SequenceGenerator(
        name = "seq_tb_user_gen",
        sequenceName = "SEQ_TB_USER",
        allocationSize = 1
)
public class User extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "seq_tb_user_gen")
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "nickname", nullable = false)
    private String nickname;

    @Column(name = "sensitivity_group", nullable = false)
    private String sensitivityGroup;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "alert_enabled", nullable = false, length = 1)
    private String alertEnabled;

    @Builder
    public User(String email, String nickname, String sensitivityGroup, String alertEnabled) {
        this.email = email;
        this.nickname = nickname;
        this.sensitivityGroup = sensitivityGroup;
        this.alertEnabled = normalizeAlertFlag(alertEnabled);
    }

    /**
     * 사용자 프로필 및 알림 설정을 변경합니다.
     */
    public void updateProfile(String nickname, String sensitivityGroup, String alertEnabled) {
        this.nickname = nickname;
        this.sensitivityGroup = sensitivityGroup;
        this.alertEnabled = normalizeAlertFlag(alertEnabled);
    }

    public boolean isAlertEnabled() {
        return "Y".equalsIgnoreCase(this.alertEnabled);
    }

    private String normalizeAlertFlag(String alertEnabled) {
        if ("N".equalsIgnoreCase(alertEnabled)) {
            return "N";
        }
        return "Y";
    }
}
