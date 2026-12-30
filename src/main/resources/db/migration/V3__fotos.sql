-- A imagem fica no S3, em ocorrencias/{ocorrencia_id}/{id}. Aqui, só o registro.
CREATE TABLE foto (
    id             UUID PRIMARY KEY,
    ocorrencia_id  UUID        NOT NULL REFERENCES ocorrencia (id),
    autor_id       UUID        NOT NULL REFERENCES usuario (id),
    criada_em      TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_foto_ocorrencia ON foto (ocorrencia_id, criada_em);
