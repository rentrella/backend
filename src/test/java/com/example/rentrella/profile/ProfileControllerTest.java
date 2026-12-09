package com.example.rentrella.profile;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.auth.security.AuthenticatedUser;
import com.example.rentrella.config.JacksonConfig;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class ProfileControllerTest {
    @Mock UserRepository users;
    @Mock RentalRepository rentals;
    @InjectMocks ProfileController controller;

    private final ObjectMapper mapper = new JacksonConfig().objectMapper();

    @Test
    void 기존_회원의_미기록_정보를_null로_응답한다() throws Exception {
        User user = User.builder().name("학생").email("s123@gsm.hs.kr").build();
        ReflectionTestUtils.setField(user, "id", 1L);
        given(users.findById(1L)).willReturn(Optional.of(user));
        given(rentals.countByUserId(1L)).willReturn(2L);

        ProfileResponse response = controller.getProfile(
                new AuthenticatedUser(1L, user.getEmail(), UserRole.USER)).getBody();
        JsonNode json = mapper.readTree(mapper.writeValueAsString(response));

        assertThat(json.get("name").asText()).isEqualTo("학생");
        assertThat(json.get("rentalCount").asLong()).isEqualTo(2L);
        assertThat(json.get("grade").isNull()).isTrue();
        assertThat(json.get("classNumber").isNull()).isTrue();
        assertThat(json.get("number").isNull()).isTrue();
        assertThat(json.get("registeredAt").isNull()).isTrue();
    }

    @Test
    void 동기화된_학적과_가입일을_응답한다() {
        User user = User.builder().name("학생").email("s123@gsm.hs.kr").build();
        ReflectionTestUtils.setField(user, "id", 1L);
        user.synchronizeStudentProfile("gsm-1", "학생", user.getEmail(), "1203", 1, 2, 3);
        user.register("encoded-password");
        given(users.findById(1L)).willReturn(Optional.of(user));

        ProfileResponse response = controller.getProfile(
                new AuthenticatedUser(1L, user.getEmail(), UserRole.USER)).getBody();

        assertThat(response.grade()).isEqualTo(1);
        assertThat(response.classNumber()).isEqualTo(2);
        assertThat(response.number()).isEqualTo(3);
        assertThat(response.registeredAt()).isEqualTo(user.getRegisteredAt());
    }
}
