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

        rental.complete();
        rentals.flush();

        assertThat(rentals.findByUserIdAndReturnedAtIsNull(user.getId())).isEmpty();
        assertThat(rentals.countByUserId(user.getId())).isEqualTo(1);
    }

    @Test
    void 반납_전_대여만_사용자와_칸을_함께_조회한다() {
        User renter = users.save(User.builder().email("s1@gsm.hs.kr").name("홍길동").build());
        User returned = users.save(User.builder().email("s2@gsm.hs.kr").name("김철수").build());
        Umbrella active = umbrellas.save(new Umbrella(1L, UmbrellaStatus.RENTED));
        Umbrella done = umbrellas.save(new Umbrella(2L, UmbrellaStatus.AVAILABLE));
        rentals.save(new Rental(renter, active));
        rentals.save(new Rental(returned, done)).complete();
        rentals.flush();

        var result = rentals.findAllActiveWithUserAndUmbrella();

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getUser().getName()).isEqualTo("홍길동");
        assertThat(result.getFirst().getUmbrella().getDeviceId()).isEqualTo(1L);
    }
}
