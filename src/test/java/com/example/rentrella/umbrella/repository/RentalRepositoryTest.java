package com.example.rentrella.umbrella.repository;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RentalRepositoryTest {
    @Autowired RentalRepository rentals;
    @Autowired UserRepository users;
    @Autowired UmbrellaRepository umbrellas;

    @Test
    void 반납하면_현재_대여에서_제외하고_기록은_남긴다() {
        User user = users.save(User.builder().email("s123@gsm.hs.kr").name("학생").build());
        Umbrella umbrella = umbrellas.save(new Umbrella(5L, UmbrellaStatus.RENTED));
        Rental rental = rentals.save(new Rental(user, umbrella));
        assertThat(rentals.findByUserIdAndReturnedAtIsNull(user.getId())).isPresent();
        assertThat(rentals.findActiveSlotRentals()).singleElement().satisfies(active -> {
            assertThat(active.getDeviceId()).isEqualTo(umbrella.getDeviceId());
            assertThat(active.getUserId()).isEqualTo(user.getId());
            assertThat(active.getRentedAt()).isNotNull();
        });

        rental.complete();
        rentals.flush();

        assertThat(rentals.findByUserIdAndReturnedAtIsNull(user.getId())).isEmpty();
        assertThat(rentals.findActiveSlotRentals()).isEmpty();
        assertThat(rentals.countByUserId(user.getId())).isEqualTo(1);
    }
}
