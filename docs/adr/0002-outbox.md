# ADR 2: outbox para publicar eventos

**Situação:** aceita

## Contexto
Uma ocorrência crítica precisa ser gravada no banco **e** virar alerta no SNS. Não existe transação que cubra os dois. Se o processo cair no meio, ou o alerta se perde, ou sai um alerta de algo que nunca foi gravado.

## Decisão
Gravar o evento na tabela `evento_saida`, na mesma transação do dado. O worker lê os pendentes a cada 2 segundos, publica no SNS e marca como publicado.

`FOR UPDATE SKIP LOCKED` permite várias réplicas do worker sem publicar o mesmo evento ao mesmo tempo.

## Consequências
- Nenhum alerta se perde se o SNS estiver fora: ele espera na tabela.
- A entrega é **pelo menos uma vez**. Se o worker cair depois de publicar e antes de confirmar no banco, o evento sai de novo. A tabela `alerta` usa o id do evento e descarta a repetição, mas um e-mail pode chegar duas vezes.
- O alerta leva até 2 segundos a mais.
- A transação fica aberta durante a chamada ao SNS. O lote de 20 limita esse tempo.
- `evento_saida` só cresce. A limpeza dos publicados ainda não existe.

## Alternativa descartada
Ler o log do PostgreSQL com o Debezium evita a consulta periódica, mas acrescenta Kafka Connect para um volume que não pede isso.
