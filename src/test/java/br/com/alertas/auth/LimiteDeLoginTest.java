package br.com.alertas.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class LimiteDeLoginTest {

    @Test
    void enderecosIpv6DoMesmoBlocoContamJuntos() {
        assertEquals(LimiteDeLogin.rede("2001:db8:1:2::1"), LimiteDeLogin.rede("2001:db8:1:2:ffff::9"));
        assertNotEquals(LimiteDeLogin.rede("2001:db8:1:2::1"), LimiteDeLogin.rede("2001:db8:1:3::1"));
    }

    @Test
    void ipv4EValorEstranhoFicamComoEstao() {
        assertEquals("203.0.113.7", LimiteDeLogin.rede("203.0.113.7"));
        assertEquals("nao:e:ip", LimiteDeLogin.rede("nao:e:ip"));
    }
}
