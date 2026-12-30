# ADR 6: Lambdas entram no banco com token do IAM

**Situação:** aceita

## Contexto
A senha do banco ficava em variável de ambiente das funções e no estado do Terraform. Guardá-la em uma tabela não resolve: para ler a tabela, a função já precisaria da senha.

## Decisão
Sem a variável `DB_PASSWORD`, a função gera um token do IAM a cada conexão. Ele é assinado com a permissão da própria função, vale 15 minutos e só serve para um usuário do banco.

Esse usuário, criado por `infra/banco/usuario-funcoes.sql`, lê apenas as colunas que as funções usam. Não alcança e-mail, senha nem refresh token.

## Consequências
- Não há senha para vazar nem para trocar.
- Gerar o token é cálculo local: não exige endpoint pago na VPC, como o Secrets Manager exigiria.
- O RDS precisa da autenticação do IAM ligada.
- No Compose, o PostgreSQL é comum e usa `DB_PASSWORD`. O caminho do IAM é testado contra um RDS do Floci, que confere a assinatura.
- A conexão é cifrada (`sslmode=require`), mas não confere o certificado do servidor. Para isso, falta empacotar o certificado do RDS e usar `verify-full`.
- A API e o worker continuam com senha, que deve vir de um cofre de segredos.
