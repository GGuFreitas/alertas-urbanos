CREATE TABLE usuario (
    id          UUID PRIMARY KEY,
    nome        VARCHAR(120) NOT NULL,
    email       VARCHAR(180) NOT NULL UNIQUE,
    senha_hash  VARCHAR(100) NOT NULL,
    papel       VARCHAR(20)  NOT NULL CHECK (papel IN ('CIDADAO', 'OPERADOR')),
    criado_em   TIMESTAMPTZ  NOT NULL
);

CREATE TABLE regiao (
    id    UUID PRIMARY KEY,
    nome  VARCHAR(120) NOT NULL,
    uf    VARCHAR(2)   NOT NULL
);
CREATE UNIQUE INDEX uk_regiao_nome_uf ON regiao (lower(nome), uf);

CREATE TABLE ocorrencia (
    id             UUID PRIMARY KEY,
    regiao_id      UUID          NOT NULL REFERENCES regiao (id),
    autor_id       UUID          NOT NULL REFERENCES usuario (id),
    tipo           VARCHAR(30)   NOT NULL CHECK (tipo IN ('NIVEL_RIO', 'QUALIDADE_AR', 'INCIDENTE_URBANO')),
    severidade     VARCHAR(20)   NOT NULL CHECK (severidade IN ('BAIXA', 'MEDIA', 'ALTA', 'CRITICA')),
    status         VARCHAR(20)   NOT NULL CHECK (status IN ('ABERTA', 'EM_ANALISE', 'RESOLVIDA', 'DESCARTADA')),
    descricao      VARCHAR(1000) NOT NULL,
    criada_em      TIMESTAMPTZ   NOT NULL,
    atualizada_em  TIMESTAMPTZ   NOT NULL,
    versao         BIGINT        NOT NULL
);

-- Atende a consulta mais comum: histórico de uma região, do mais novo para o mais antigo.
CREATE INDEX ix_ocorrencia_regiao_data ON ocorrencia (regiao_id, criada_em DESC);
CREATE INDEX ix_ocorrencia_data ON ocorrencia (criada_em DESC);
