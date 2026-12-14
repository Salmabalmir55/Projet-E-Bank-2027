package net.balmir.notificationservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean JwtDecoder jwtDecoder;

    @Test
    void sansJetonOnEstRefuse() throws Exception {
        mvc.perform(get("/notifications/mine")).andExpect(status().isUnauthorized());
    }

    @Test
    void unConseillerNaPasAccesAuxNotificationsDesClients() throws Exception {
        mvc.perform(get("/notifications/mine").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADVISOR"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void leClientAccedeASesNotifications() throws Exception {
        var client = jwt().jwt(j -> j.subject("client-sec")).authorities(new SimpleGrantedAuthority("ROLE_CLIENT"));
        mvc.perform(get("/notifications/mine").with(client)).andExpect(status().isOk());
        mvc.perform(get("/notifications/mine/unread-count").with(client)).andExpect(status().isOk());
        mvc.perform(post("/notifications/999999/read").with(client)).andExpect(status().isNotFound());
    }
}
