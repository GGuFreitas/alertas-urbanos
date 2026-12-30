# Roteiro do projeto

O sistema cresce em fases. Cada uma resolve um problema que a anterior deixou.

## Fase 1: API REST + Kubernetes local

**Problema:** ter um sistema correto, seguro e que sobe igual em qualquer lugar.

### Leia o código nesta ordem
1. `V1__esquema_inicial.sql`: o modelo de dados.
2. `StatusOcorrencia` e `Ocorrencia`: a regra de negócio, sem Spring.
3. `OcorrenciaService` e `OcorrenciaController`.
4. `SegurancaConfig` e `AuthService`.
5. `Dockerfile`, depois `k8s/local/api.yaml`.

### Quebre de propósito
| Faça isto | Observe |
|---|---|
| `kubectl -n alertas delete pod -l app=alertas-api` | o Deployment recria os pods |
| `kubectl -n alertas scale statefulset postgres --replicas=0` | os pods saem do balanceamento (readiness), mas **não reiniciam** (liveness). Volte com `--replicas=1` |
| Troque a imagem para `alertas-api:naoexiste` e aplique | o deploy trava, e a versão antiga continua no ar. Desfaça com `kubectl -n alertas rollout undo deployment/alertas-api` |
| Baixe `limits.memory` para `128Mi` | `OOMKilled` em `kubectl -n alertas describe pod` |
| Gere carga com [hey](https://github.com/rakyll/hey) ou [k6](https://k6.io) | o HPA cria pods: `kubectl -n alertas get hpa -w` |

### Próximos passos
1. `GET /api/usuarios/eu`, que devolve o usuário logado.
2. Tabela `historico_status` (em uma migration nova): quem mudou, de qual status para qual, e quando. Grave na mesma transação da mudança.
3. Documentação OpenAPI com springdoc.
4. Um teste de integração para cada item acima.

**Pronto quando** você souber explicar: liveness x readiness; por que o Flyway cria as tabelas e o Hibernate só valida; o que é N+1 e como o `EntityGraph` evita; o que o `@Version` protege; por que o JWT não pode ser revogado antes de expirar, e como o refresh token contorna isso ([ADR 5](adr/0005-sessao-com-refresh-token.md)).

### Leve para a AWS
Em `infra/terraform/fase-1`, crie VPC, RDS em sub-rede privada, ECS Fargate e ALB. Faça uma vez pelo console para entender e depois em Terraform. Suba, teste e rode `terraform destroy` no mesmo dia.

## Fase 2: eventos (SQS, SNS, EventBridge)

**Problema:** uma enchente gera milhares de leituras por minuto. Gravar tudo de forma síncrona derruba a API.

1. `POST /api/leituras` só valida, publica na SQS e responde `202 Accepted`.
2. Um segundo serviço, `alertas-worker`, consome a fila e grava. No Kubernetes, é outro Deployment.
3. Leitura crítica publica em um tópico SNS, que entrega para e-mail e para outra fila.
4. DLQ para mensagens que falham 3 vezes.
5. EventBridge Scheduler verifica a cada 15 minutos se algum sensor parou.
6. Padrão **outbox**: grave a ocorrência e o evento na mesma transação e publique depois.
7. Escale o worker pelo tamanho da fila com KEDA.

### Leia o código nesta ordem
1. `infra/terraform/fase-2-eventos`: filas, tópico e agendamento.
2. `Sensor`: quando uma leitura vira alerta, sem Spring.
3. `LeituraController`, `ConsumidorDeLeituras` e `SensorService`.
4. `CaixaDeSaida`, `PublicadorDeEventos` e `ConsumidorDeAlertas`.
5. As decisões em [docs/adr](adr).

### Quebre de propósito
| Faça isto | Observe |
|---|---|
| `docker compose stop worker` e envie leituras | a API continua respondendo 202. Com `start`, tudo é processado |
| Envie leitura de um sensor que não existe | depois de 3 tentativas (cerca de 1 min 30 s), ela aparece em `leituras-dlq` |
| Envie a mesma leitura duas vezes, com o mesmo `id` | uma linha só em `leitura` |
| `docker compose stop floci` e registre uma ocorrência CRITICA | ela é gravada, e o evento espera em `evento_saida` |

### Próximos passos
1. Apagar de `evento_saida` o que foi publicado há mais de 7 dias.
2. Alarme no CloudWatch quando uma DLQ tiver mensagem.

**Pronto quando** você souber explicar: por que o consumidor precisa ser idempotente; visibility timeout; o que fazer com o que cai na DLQ; que problema o outbox resolve; SQS x Kafka.

## Fase 3: serverless (S3, Lambda, API Gateway)

**Problema:** relatórios e fotos são trabalho raro e pesado. Não vale manter servidor ligado para isso.

1. Upload de foto direto para o S3 com URL pré-assinada.
2. Lambda em Java gera a miniatura e grava em **outro bucket**. Se gravar no mesmo, ela dispara a si mesma sem parar.
3. Lambda agendada gera o CSV mensal por região.
4. Meça o cold start com e sem SnapStart.

### Leia o código nesta ordem
1. `FotoController` e `Arquivos`: a URL pré-assinada.
2. `MiniaturaHandler` e `Miniatura`, em `funcoes/`.
3. `RelatorioHandler` e `StatusHandler`.
4. `infra/terraform/fase-3-serverless`, com `config/dev.tfvars` ao lado de `config/prod.tfvars.exemplo`.
5. As decisões 3, 4 e 8 em [docs/adr](adr).

### Quebre de propósito
| Faça isto | Observe |
|---|---|
| Envie um arquivo de texto como `image/png` | a foto aparece sem miniatura, e o motivo está no log da função |
| Chame `GET /status` depois de 5 minutos parado e de novo em seguida | a primeira chamada é o cold start |
| Na função `miniatura` do Terraform, troque `BUCKET_MINIATURAS` para o bucket `fotos` e rode `docker compose up --build` | a função se recusa a rodar, em vez de entrar em loop |

### Próximos passos
1. Medir o cold start com e sem SnapStart. O Floci não simula isso: precisa de conta na AWS.
2. Conferir o certificado do RDS nas funções (`sslmode=verify-full`).
3. Apagar o registro de fotos que nunca foram enviadas.

**Pronto quando** você souber explicar: cold start; quando Lambda sai mais caro que container; a permissão mínima da função.

## Fase 4: escala (DynamoDB, Redis)

**Problema:** o painel consulta o status atual de milhares de pontos o tempo todo.

1. Telemetria no DynamoDB: chave de partição `SENSOR#id`, ordenação por data, TTL de 30 dias.
2. Último status em Redis, com cache-aside e TTL. Localmente, use um container `redis` ou `valkey`.
3. Teste de carga antes e depois. Anote p95 no README.

**Pronto quando** você souber explicar: partição quente; por que modelar a partir das consultas; como o cache fica desatualizado e o que fazer a respeito.

## Fase 5: EKS e operação

**Problema:** rodar isso como um time de verdade roda.

1. EKS com Terraform, criado e destruído no mesmo dia.
2. Pod Identity: os pods acessam SQS e S3 sem chave fixa.
3. Helm chart próprio, com valores por ambiente.
4. Argo CD: o cluster se atualiza a partir do Git.
5. GitHub Actions publicando no ECR por OIDC, sem chave da AWS guardada.
6. Prometheus, Grafana e OpenTelemetry: um painel e um alerta que faça sentido.

**Pronto quando** você souber explicar: o caminho de um `git push` até o pod novo atender; IAM no pod; ECS x EKS.

## Custos na AWS

Preços consultados em dezembro de 2026, região us-east-1. Confira antes de criar qualquer coisa.

- **O Free Tier mudou.** Contas novas recebem até US$ 200 em créditos (US$ 100 no cadastro e até US$ 100 completando atividades). O plano gratuito acaba em 6 meses ou quando os créditos acabam. Não conte com os 12 meses de t3.micro que tutoriais antigos citam. Quem já teve conta não recebe os créditos.
- **Abra a conta só quando a fase 1 estiver rodando no kind.** O prazo de 6 meses começa no cadastro.
- **EKS:** US$ 0,10 por hora só pelo control plane, cerca de US$ 73 por mês, mais as máquinas. Aprenda no kind e use o EKS por algumas horas. Veja se ele está incluído no seu plano da conta.
- **Cobram por hora mesmo parados:** NAT Gateway, load balancer, RDS e ElastiCache. Rode `terraform destroy` ao terminar.
- **RDS parado volta sozinho depois de 7 dias.** Para estudo, destrua em vez de parar.
- **Orçamento é aviso, não trava.** O alerta chega com atraso e não desliga nada.

### Simular a AWS localmente
A partir da fase 2, os serviços da AWS rodam na própria máquina com o [Floci](https://github.com/floci-io/floci), um emulador aberto que não pede conta nem token.
