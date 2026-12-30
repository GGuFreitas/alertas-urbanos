-- Contador compartilhado por todas as réplicas da API.
CREATE TABLE tentativa_login (
    chave       VARCHAR(64) PRIMARY KEY,   -- SHA-256: não guarda e-mail nem IP
    tentativas  INT         NOT NULL,
    inicio      TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_tentativa_login_inicio ON tentativa_login (inicio);
