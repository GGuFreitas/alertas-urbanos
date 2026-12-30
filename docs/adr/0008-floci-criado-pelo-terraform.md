# ADR 8: o Floci é criado pelo mesmo Terraform da AWS

**Situação:** aceita

## Contexto
O código Java já era o mesmo no Floci e na AWS, mas os recursos eram descritos duas vezes: em scripts para o Floci e em Terraform para a AWS. Uma mudança feita só em um dos lados passava nos testes e falhava no outro.

## Decisão
A imagem `infra/floci/Dockerfile` leva o Terraform junto. Ao subir, o Floci aplica `fase-2-eventos` e `fase-3-serverless`, e só então fica pronto. Compose, Kubernetes e testes usam essa imagem.

O que muda entre os ambientes está em `config/dev.tfvars` e `config/prod.tfvars.exemplo`:

| Variável | Floci | AWS |
|---|---|---|
| `rede` | nula: as funções usam a rede do Compose | VPC e grupo de segurança do RDS |
| `db_senha` | a senha local | nula: token do IAM |
| `s3_path_style` | verdadeiro | falso |

O Terraform recusa `db_senha` junto com `rede`, para a senha não voltar à AWS por engano.

## Consequências
- Cada execução local e cada CI testam o Terraform de verdade, e não só a sintaxe.
- Subir o emulador ficou mais lento, e a imagem, maior: ela leva o provider da AWS.
- No Kubernetes e nos testes da API, a imagem vai sem as funções e cria só os buckets da fase 3.
- A parte de rede e o token do IAM não rodam no Compose. O token tem teste próprio ([ADR 6](0006-banco-sem-senha-nas-lambdas.md)).
- O Floci não verifica permissões do IAM por padrão: uma permissão que falte só aparece na AWS.
- As versões dos providers ficam travadas em `.terraform.lock.hcl`, iguais no Floci e na AWS.
