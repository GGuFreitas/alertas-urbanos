package br.com.alertas.sensor;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SensorTest {

    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");

    private final Sensor sensor =
            new Sensor("RIO-01", UUID.randomUUID(), TipoSensor.NIVEL_RIO, new BigDecimal("4"));

    @Test
    void alertaSoQuandoPassaDeNormalParaCritico() {
        assertFalse(medir("3.999", 1));
        assertTrue(medir("4.000", 2));
        assertFalse(medir("7", 3));
        assertFalse(medir("1", 4));
        assertTrue(medir("5", 5));
    }

    @Test
    void ignoraLeituraForaDeOrdem() {
        medir("1", 10);
        assertFalse(medir("9", 5));
        assertFalse(sensor.isEmAlerta());
    }

    @Test
    void saiDoSilencioQuandoVoltaAEnviar() {
        sensor.marcarSilencioso();
        medir("1", 1);
        assertFalse(sensor.isSilencioso());
    }

    private boolean medir(String valor, int minuto) {
        return sensor.registrar(new BigDecimal(valor), T0.plusSeconds(60L * minuto));
    }
}
