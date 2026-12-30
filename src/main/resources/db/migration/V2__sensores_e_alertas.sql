CREATE TABLE sensor (
    id                 UUID PRIMARY KEY,
    codigo             VARCHAR(60)    NOT NULL UNIQUE,
    regiao_id          UUID           NOT NULL REFERENCES regiao (id),
    tipo               VARCHAR(30)    NOT NULL CHECK (tipo IN ('NIVEL_RIO', 'QUALIDADE_AR')),
    limite_alerta      NUMERIC(12, 3) NOT NULL,
    ultimo_valor       NUMERIC(12, 3),
    ultima_leitura_em  TIMESTAMPTZ,
    em_alerta          BOOLEAN        NOT NULL,
    silencioso         BOOLEAN        NOT NULL,
    criado_em          TIMESTAMPTZ    NOT NULL
);

-- O id vem de quem envia: a mesma mensagem entregue duas vezes grava uma linha só.
CREATE TABLE leitura (
    id           UUID PRIMARY KEY,
    sensor_id    UUID           NOT NULL REFERENCES sensor (id),
    valor        NUMERIC(12, 3) NOT NULL,
    medida_em    TIMESTAMPTZ    NOT NULL,
    recebida_em  TIMESTAMPTZ    NOT NULL DEFAULT now()
);
CREATE INDEX ix_leitura_sensor_data ON leitura (sensor_id, medida_em DESC);

-- Outbox: eventos gravados na transação do negócio e publicados depois.
CREATE TABLE evento_saida (
    id            UUID PRIMARY KEY,
    tipo          VARCHAR(40) NOT NULL,
    conteudo      TEXT        NOT NULL,
    criado_em     TIMESTAMPTZ NOT NULL,
    publicado_em  TIMESTAMPTZ
);
-- Índice parcial: só guarda o que falta publicar, então continua pequeno.
CREATE INDEX ix_evento_saida_pendente ON evento_saida (criado_em) WHERE publicado_em IS NULL;

-- O id é o do evento, para a entrega repetida do SNS não duplicar o alerta.
CREATE TABLE alerta (
    id         UUID PRIMARY KEY,
    tipo       VARCHAR(40)  NOT NULL CHECK (tipo IN ('OCORRENCIA_CRITICA', 'LEITURA_CRITICA', 'SENSOR_SILENCIOSO')),
    regiao_id  UUID         NOT NULL REFERENCES regiao (id),
    origem_id  UUID         NOT NULL,
    mensagem   VARCHAR(500) NOT NULL,
    criado_em  TIMESTAMPTZ  NOT NULL
);
CREATE INDEX ix_alerta_data ON alerta (criado_em DESC);
