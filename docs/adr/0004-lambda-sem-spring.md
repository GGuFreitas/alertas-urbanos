# ADR 4: funções Lambda em Java puro

**Situação:** aceita

## Contexto
Uma Lambda parada precisa iniciar a JVM antes de responder. Tudo que carrega na partida atrasa essa primeira chamada, e o contexto do Spring é a maior parte dela.

## Decisão
Um projeto Maven separado, em `funcoes/`, só com a interface da Lambda, o cliente do S3 e o driver do PostgreSQL. As três funções usam o mesmo jar, cada uma com a sua classe de entrada e a sua permissão. Na AWS, o SnapStart fica ligado.

## Consequências
- Jar de cerca de 11 MB e partida mais curta.
- Não há JPA: as consultas são SQL direto. Um teste as executa contra as migrations da API, para uma mudança no esquema quebrar no build.
- As funções leem o mesmo banco da API, então dependem do esquema dela.
- Cada execução abre uma conexão no banco. O API Gateway limita a rota pública a 10 chamadas por segundo.
- A senha do banco fica em variável de ambiente da função. Buscá-la no Secrets Manager de dentro da VPC exigiria um endpoint cobrado por hora.
