package com.example.rentrella.umbrella.controller;

import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.auth.security.AuthenticatedUser;
import com.example.rentrella.umbrella.dto.RentRequest;
import com.example.rentrella.umbrella.dto.RentResponse;
import com.example.rentrella.umbrella.service.UmbrellaService;
import com.example.rentrella.umbrella.service.LossReportService;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class UmbrellaControllerTest {
    @Test
    void 대여_요청에_로그인한_사용자의_ID를_사용한다() {
        UmbrellaService service = mock(UmbrellaService.class);
        UmbrellaController controller = new UmbrellaController(service, mock(LossReportService.class));
        AuthenticatedUser user = new AuthenticatedUser(3L, "s123@gsm.hs.kr", UserRole.USER);
        given(service.rentUmbrella(3L, 1L)).willReturn(RentResponse.accepted());

        assertThat(controller.rentUmbrella(user, new RentRequest(1L)).getBody())
                .isEqualTo(RentResponse.accepted());
    }
}
