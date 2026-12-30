# ADR 1: SQS em vez de Kafka

**Situação:** aceita

## Contexto
Uma enchente gera um pico de leituras. A API precisa aceitar rápido, e outro processo grava no ritmo dele. Cada leitura tem um só destino, e ninguém precisa reler o histórico pela fila: ele fica no PostgreSQL.

## Decisão
Usar SQS padrão para as filas e SNS para entregar cada alerta a mais de um destino.

## Consequências
- Não há servidor para operar, e o custo acompanha o uso. O Kafka gerenciado (MSK) cobra por hora mesmo parado.
- DLQ e novas tentativas são configuração, não código.
- A SQS padrão pode **repetir** e **trocar a ordem** das mensagens. O consumidor descarta leitura com `id` já gravado e ignora a que for mais antiga que a última do sensor.
- Uma leitura crítica que chega depois de outra mais nova é gravada, mas não gera alerta.
- Não dá para reprocessar mensagens já consumidas.

## Quando rever
Se vários sistemas precisarem ler as mesmas leituras, cada um no seu ritmo, ou se for preciso reprocessar o passado.
