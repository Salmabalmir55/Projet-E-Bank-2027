package net.balmir.ebankbot.agents;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EbankAIAgentPromptTest {

    @Test
    void leModeleEstInviteAUtiliserLesOutilsEtNonARepondreJeNeSaisPas() {
        String p = EbankAIAgent.SYSTEM_PROMPT;
        assertTrue(p.contains("appelez d'abord les outils"));
        assertFalse(p.toUpperCase().contains("JE NE SAIS PAS"));
    }

    @Test
    void leModeleNeCreeJamaisDeDemandeDeCredit() {
        String p = EbankAIAgent.SYSTEM_PROMPT;
        assertTrue(p.contains("/credit"));
        assertTrue(p.contains("jamais de demande"));
    }
}
