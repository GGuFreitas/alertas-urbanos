-- Guarda só o hash: quem ler a tabela não consegue usar o token.
CREATE TABLE refresh_token (
    id           UUID PRIMARY KEY,
    usuario_id   UUID        NOT NULL REFERENCES usuario (id),
    sessao_id    UUID        NOT NULL,           -- o mesmo valor em todos os tokens de um login
    token_hash   VARCHAR(64) NOT NULL UNIQUE,    -- SHA-256 em hexadecimal
    criado_em    TIMESTAMPTZ NOT NULL,
    expira_em    TIMESTAMPTZ NOT NULL,
    usado_em     TIMESTAMPTZ,
    revogado_em  TIMESTAMPTZ
);
CREATE INDEX ix_refresh_token_sessao ON refresh_token (sessao_id);
CREATE INDEX ix_refresh_token_expiracao ON refresh_token (expira_em);
