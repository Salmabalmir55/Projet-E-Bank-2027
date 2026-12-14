package net.balmir.creditservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Verifie cote serveur: authentification, roles et isolation entre clients. */
@SpringBootTest
@AutoConfigureMockMvc
class CreditSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean JwtDecoder jwtDecoder;

    private static final String BODY = "{\"amount\":15000,\"durationMonths\":24}";

    /** Jeton Keycloak simule: sujet, nom d'utilisateur et role du realm. */
    private static RequestPostProcessor token(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub).claim("preferred_username", sub)
                .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + role));
    }

    private String deposit(String clientSub) throws Exception {
        String json = mvc.perform(post("/credits").with(token(clientSub, "CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.replaceAll(".*\"reference\":\"([^\"]+)\".*", "$1");
    }

    @Test
    void sansJetonToutEstRefuse() throws Exception {
        mvc.perform(post("/credits").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/credits/mine")).andExpect(status().isUnauthorized());
    }

    @Test
    void leClientDeposeEtConsulteSesDemandes() throws Exception {
        String ref = deposit("sec-alice");
        mvc.perform(get("/credits/mine").with(token("sec-alice", "CLIENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].reference").value(ref));
    }

    @Test
    void leClientNeVoitPasLesDemandesDUnAutre() throws Exception {
        String ref = deposit("sec-bob");
        mvc.perform(get("/credits/" + ref).with(token("sec-carol", "CLIENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/credits/mine").with(token("sec-carol", "CLIENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void leClientNePeutNiListerToutNiDecider() throws Exception {
        String ref = deposit("sec-dave");
        mvc.perform(get("/credits").with(token("sec-dave", "CLIENT"))).andExpect(status().isForbidden());
        mvc.perform(post("/credits/" + ref + "/decision").with(token("sec-dave", "CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"ACCEPTED\",\"reason\":\"je me l'accorde\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void leConseillerTraiteMaisNeDeposePas() throws Exception {
        String ref = deposit("sec-erin");
        mvc.perform(get("/credits").with(token("conseiller1", "ADVISOR"))).andExpect(status().isOk());
        mvc.perform(post("/credits").with(token("conseiller1", "ADVISOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(post("/credits/" + ref + "/decision").with(token("conseiller1", "ADVISOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"ACCEPTED\",\"reason\":\"Dossier solide\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.decidedBy").value("conseiller1"));
    }

    @Test
    void leTableauDeBordEstReserveAuConseiller() throws Exception {
        mvc.perform(get("/credits/dashboard").with(token("sec-frank", "CLIENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/credits/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/credits/dashboard").with(token("conseiller1", "ADVISOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").isNumber());
        mvc.perform(get("/credits/dashboard?from=2030-02-01T00:00:00Z&to=2030-01-01T00:00:00Z")
                        .with(token("conseiller1", "ADVISOR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void lEndpointMcpExigeLaCleDeServiceDuBot() throws Exception {
        mvc.perform(post("/mcp").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/mcp").header("X-Service-Key", "mauvaise-cle")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        // Un jeton Keycloak de client ne donne pas acces a /mcp: seule la cle de service du bot le permet.
        mvc.perform(post("/mcp").with(token("sec-gus", "CLIENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void laLiaisonTelegramEstReserveeAuClientAuthentifie() throws Exception {
        mvc.perform(post("/telegram/link-code")).andExpect(status().isUnauthorized());
        mvc.perform(post("/telegram/link-code").with(token("conseiller1", "ADVISOR"))).andExpect(status().isForbidden());
        mvc.perform(post("/telegram/link-code").with(token("sec-hal", "CLIENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").isString());
        mvc.perform(get("/telegram/status").with(token("sec-hal", "CLIENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.linked").value(false));
    }
}
