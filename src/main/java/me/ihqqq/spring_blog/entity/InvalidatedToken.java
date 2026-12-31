package me.ihqqq.spring_blog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.*;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Persistable;

import java.util.Date;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@Entity
@Table(name = "invalidated_token", indexes = {
        @Index(name = "idx_invalidated_token_expiry_time", columnList = "expiry_time")
})
public class InvalidatedToken implements Persistable<String> {
    @Id
    String id;
    Date expiryTime;

    @Override
    public boolean isNew() {
        return true;
    }
}