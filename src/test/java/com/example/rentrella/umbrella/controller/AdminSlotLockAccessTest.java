package com.example.rentrella.umbrella.controller;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.auth.security.JwtTokenProvider;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminSlotLockAccessTest {

    @Autowired MockMvc mvc;
    @Autowired JwtTokenProvider tokens;
    @Autowired UserRepository users;
    @Autowired UmbrellaRepository umbrellas;

    @Test
    void 슬롯은_로그인한_사용자가_볼_수_있고_관리자만_잠근다() throws Exception {
        long deviceId = 42L;
        umbrellas.saveAndFlush(new Umbrella(deviceId, UmbrellaStatus.AVAILABLE));
        User member = saveUser("member@example.com", UserRole.USER);
        User admin = saveUser("admin@example.com", UserRole.ADMIN);

        mvc.perform(lockRequest(deviceId)).andExpect(status().isUnauthorized());

        mvc.perform(get("/umbrella/slots").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk());
        mvc.perform(lockRequest(deviceId).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isForbidden());
        assertThat(umbrellas.findByDeviceId(deviceId).orElseThrow().getStatus())
                .isEqualTo(UmbrellaStatus.AVAILABLE);

        mvc.perform(lockRequest(deviceId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOCKED"))
                .andExpect(jsonPath("$.message").value("고장으로 사용할 수 없어요"));
        assertThat(umbrellas.findByDeviceId(deviceId).orElseThrow().getStatus())
                .isEqualTo(UmbrellaStatus.LOCKED);
    }

    private MockHttpServletRequestBuilder lockRequest(long deviceId) {
        return post("/umbrella/slots/{deviceId}/lock", deviceId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"BROKEN\"}");
    }

    private String bearer(User user) {
        return "Bearer " + tokens.createAccessToken(user);
    }

    private User saveUser(String email, UserRole role) {
        return users.saveAndFlush(User.builder().name("테스트 계정").email(email).role(role).build());
    }
}
