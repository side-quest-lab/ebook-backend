package com.ebook.backend.stats.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Persistable;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("user_achievements")
public class UserAchievement implements Persistable<String> {

    @Id
    @Column("id")
    private String id;

    @Column("user_id")
    private String userId;

    @Column("achievement_id")
    private String achievementId;

    @Column("unlocked_at")
    private LocalDateTime unlockedAt;

    @Transient
    private boolean isNew;

    @Override
    public boolean isNew() {
        return isNew;
    }
}
