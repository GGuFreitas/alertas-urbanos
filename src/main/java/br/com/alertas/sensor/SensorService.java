package br.com.alertas.sensor;

import br.com.alertas.alerta.CaixaDeSaida;
import br.com.alertas.alerta.TipoAlerta;
import br.com.alertas.comum.ConflitoException;
import br.com.alertas.comum.NaoEncontradoException;
import br.com.alertas.regiao.RegiaoRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SensorService {

    private final SensorRepository sensores;
    private final RegiaoRepository regioes;
    private final CaixaDeSaida saida;
    private final Duration silencioMaximo;

    SensorService(SensorRepository sensores, RegiaoRepository regioes, CaixaDeSaida saida,
            @Value("${app.sensores.silencio-maximo}") Duration silencioMaximo) {
        this.sensores = sensores;
        this.regioes = regioes;
        this.saida = saida;
        this.silencioMaximo = silencioMaximo;
    }

    @Transactional
    public Sensor cadastrar(String codigo, UUID regiaoId, TipoSensor tipo, BigDecimal limiteAlerta) {
        if (!regioes.existsById(regiaoId)) {
            throw new NaoEncontradoException("Região não encontrada");
        }
        if (sensores.existsByCodigo(codigo)) {
            throw new ConflitoException("Sensor já cadastrado");
        }
        return sensores.save(new Sensor(codigo, regiaoId, tipo, limiteAlerta));
    }

    @Transactional(readOnly = true)
    public List<Sensor> listar() {
        return sensores.findAll(Sort.by("codigo"));
    }

    /** Pode receber a mesma leitura mais de uma vez: a SQS entrega "pelo menos uma vez". */
    @Transactional
    public void processar(LeituraRecebida leitura) {
        // Sensor desconhecido lança erro de propósito: depois de 3 tentativas, a mensagem vai para a DLQ.
        Sensor sensor = sensores.findByCodigo(leitura.sensor())
                .orElseThrow(() -> new NaoEncontradoException("Sensor não cadastrado: " + leitura.sensor()));
        if (sensores.inserirLeitura(leitura.id(), sensor.getId(), leitura.valor(), leitura.medidaEm()) == 0) {
            return;
        }
        if (sensor.registrar(leitura.valor(), leitura.medidaEm())) {
            saida.registrar(TipoAlerta.LEITURA_CRITICA, sensor.getRegiaoId(), sensor.getId(),
                    "Sensor " + sensor.getCodigo() + " mediu " + leitura.valor().toPlainString()
                            + " (limite " + sensor.getLimiteAlerta().toPlainString() + ")");
        }
    }

    /** Alerta uma vez por silêncio: a marca só sai quando o sensor volta a enviar. */
    @Transactional
    public void verificarSilencio() {
        for (Sensor sensor : sensores.travarSemLeituraDesde(Instant.now().minus(silencioMaximo))) {
            sensor.marcarSilencioso();
            saida.registrar(TipoAlerta.SENSOR_SILENCIOSO, sensor.getRegiaoId(), sensor.getId(),
                    "Sensor " + sensor.getCodigo() + " parou de enviar leituras");
        }
    }
}
