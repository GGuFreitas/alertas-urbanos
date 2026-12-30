-- Usuário das Lambdas no RDS. Rode uma vez, com o dono do banco, depois das migrations.
-- Não tem senha: entra só com token do IAM. E só lê as colunas que as funções usam,
-- então não alcança e-mail, senha nem refresh token.
CREATE USER alertas_funcoes;
GRANT rds_iam TO alertas_funcoes;
GRANT USAGE ON SCHEMA public TO alertas_funcoes;
GRANT SELECT ON regiao TO alertas_funcoes;
GRANT SELECT (id, regiao_id, severidade, status, criada_em) ON ocorrencia TO alertas_funcoes;
GRANT SELECT (regiao_id, criado_em) ON alerta TO alertas_funcoes;
