# ADR 5: sessão com refresh token

**Situação:** aceita

## Contexto
O login devolvia só um JWT de 1 hora. Um JWT vale até expirar: não havia como sair da conta nem cortar o acesso de um token roubado.

## Decisão
O login devolve dois tokens:

- **Acesso:** o JWT de sempre, agora com 15 minutos. A API o confere sem ir ao banco.
- **Refresh:** 256 bits aleatórios, guardados na tabela `refresh_token` só como SHA-256. Serve apenas para pedir outro par em `POST /api/auth/renovar`.

Cada refresh token vale **uma vez**. Se um já usado aparecer de novo, a sessão inteira é encerrada: alguém o copiou, e não dá para saber quem é o dono. A sessão dura no máximo 7 dias a partir do login, mesmo renovando.

## Consequências
- `POST /api/auth/sair` encerra a sessão, mas o JWT já emitido ainda vale por até 15 minutos. Cortar na hora exigiria consultar o banco em toda chamada.
- Mudança de papel passa a valer na próxima renovação.
- Um cliente que renova duas vezes ao mesmo tempo com o mesmo token perde a sessão e precisa entrar de novo.
- Quem ler a tabela não consegue usar os tokens.
- O worker apaga os expirados todo dia, às 3h (UTC).
