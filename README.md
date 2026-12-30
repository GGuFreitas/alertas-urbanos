# Alertas Urbanos

Plataforma de alertas e monitoramento: pessoas e sensores registram ocorrências (nível de rio, qualidade do ar, incidentes urbanos) e operadores acompanham até a solução.

Este repositório está na **fase 3**: a API recebe leituras de sensores por uma fila, um worker gera alertas, e funções Lambda cuidam de fotos, relatórios e do status público. Tudo roda na sua máquina, em Docker ou em Kubernetes local, com a AWS simulada pelo [Floci](https://github.com/floci-io/floci). As próximas fases estão em [docs/ROTEIRO.md](docs/ROTEIRO.md).

**Stack:** Java 21, Spring Boot 4.2, Spring Security (JWT), JPA/Hibernate, Flyway, PostgreSQL 17, SQS, SNS e EventBridge Scheduler (Spring Cloud AWS), S3, Lambda e API Gateway, Testcontainers, Docker, Kubernetes (kind + Kustomize + KEDA), Terraform, GitHub Actions.

```mermaid
flowchart LR
    S[Sensores] -->|POST /api/leituras| API
    P[Pessoas] -->|POST /api/ocorrencias| API
    API -->|202| F1[(SQS leituras)] --> W[Worker]
    API --> DB[(PostgreSQL)]
    W --> DB
    E[EventBridge Scheduler] -->|15 min| F2[(SQS verificacoes)] --> W
    W -->|outbox| T{{SNS alertas}}
    T --> F3[(SQS alertas-notificacoes)] --> W
    T -.->|só na AWS| M[E-mail]
    P -->|PUT com URL pré-assinada| B1[(S3 fotos)] --> L1[Lambda miniatura] --> B2[(S3 miniaturas)]
    E -->|todo dia 1| L2[Lambda relatório] --> B3[(S3 relatórios)]
    DB --> L2
    Q[Público] -->|GET /status| G[API Gateway] --> L3[Lambda status]
    DB --> L3
```

## 1. Rodar com Docker

Precisa só do Docker. A primeira vez demora alguns minutos, para montar as imagens. Depois, cerca de um minuto e meio: ao subir, o Floci cria os recursos com o Terraform. Uma função Lambda roda em container próprio, então o Floci recebe acesso ao Docker da sua máquina (`docker.sock`). Use só em ambiente local.

```bash
docker compose up --build
curl http://localhost:8080/actuator/health/readiness     # {"status":"UP"}
```

Para programar pela IDE: `docker compose up -d db floci` e rode `AlertasApplication` com o profile `local`.

### Dev e produção

Floci e AWS usam o mesmo código. Só mudam as variáveis: [config/dev.env](config/dev.env) é o que o Compose usa, e [config/prod.env.exemplo](config/prod.env.exemplo) lista as mesmas para a AWS. Um teste confere que as duas listas batem.

Os recursos também são os mesmos: o Floci aplica o Terraform de `infra/terraform` ([ADR 8](docs/adr/0008-floci-criado-pelo-terraform.md)). Mudam só os valores de [config/dev.tfvars](config/dev.tfvars) e [config/prod.tfvars.exemplo](config/prod.tfvars.exemplo). Mudou o Terraform? Rode `docker compose up --build -d`.

## 2. Usar a API

| Método e rota | Quem pode | O que faz |
|---|---|---|
| `POST /api/auth/registro` | todos | cria usuário (sempre CIDADAO) |
| `POST /api/auth/login` | todos | devolve o token de acesso (15 min) e o refresh token (7 dias). Depois de 5 erros, 429 por até 15 min |
| `POST /api/auth/renovar` | quem tem o refresh token | troca por um par novo; o antigo deixa de valer |
| `POST /api/auth/sair` | quem tem o refresh token | encerra a sessão |
| `GET /api/regioes` | logado | lista regiões |
| `POST /api/regioes` | OPERADOR | cadastra região |
| `POST /api/ocorrencias` | logado | registra ocorrência |
| `GET /api/ocorrencias?regiaoId=&status=&severidade=&pagina=&tamanho=` | logado | lista com filtros |
| `GET /api/ocorrencias/{id}` | logado | busca uma |
| `PATCH /api/ocorrencias/{id}/status` | OPERADOR | muda o status |
| `POST /api/sensores` | OPERADOR | cadastra sensor, com o limite de alerta |
| `GET /api/sensores` | OPERADOR | lista sensores e o estado de cada um |
| `POST /api/leituras` | OPERADOR | põe a leitura na fila e responde 202 |
| `GET /api/alertas?pagina=&tamanho=` | OPERADOR | lista os alertas gerados |
| `POST /api/ocorrencias/{id}/fotos` | autor ou OPERADOR | devolve a URL para enviar uma foto |
| `GET /api/ocorrencias/{id}/fotos` | logado | lista fotos e miniaturas |
| `GET /api/relatorios/{mes}` | OPERADOR | link do CSV do mês, como `2026-11` |

Exemplo no Bash (no Windows, use o Git Bash ou o WSL). No Compose, o operador de desenvolvimento já existe:

```bash
API=http://localhost:8080
TOKEN=$(curl -s $API/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"operador@local.dev","senha":"operador123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')

curl -s $API/api/regioes -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"nome":"Zona Leste","uf":"SP"}'
```

Para ver um alerta nascer, use o `id` da região que voltou acima:

```bash
H=(-H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json')
curl -s $API/api/sensores "${H[@]}" \
  -d '{"codigo":"RIO-01","regiaoId":"<id da região>","tipo":"NIVEL_RIO","limiteAlerta":4}'
curl -s $API/api/leituras "${H[@]}" \
  -d "{\"sensor\":\"RIO-01\",\"valor\":5.2,\"medidaEm\":\"$(date -u +%FT%TZ)\"}"
sleep 3; curl -s $API/api/alertas "${H[@]}"
```

Para enviar uma foto, peça a URL e faça um PUT direto no S3. Tipo e tamanho precisam ser os informados:

```bash
curl -s $API/api/ocorrencias/<id>/fotos "${H[@]}" -d "{\"tipo\":\"image/jpeg\",\"tamanho\":$(wc -c < foto.jpg)}"
curl -X PUT -H 'Content-Type: image/jpeg' --data-binary @foto.jpg '<url>'
```

O relatório sai sozinho no dia 1. Para gerar na hora:

```bash
docker compose exec floci aws lambda invoke --function-name relatorio-mensal \
  --cli-binary-format raw-in-base64-out --payload '{"mes":"2026-12"}' /dev/stdout
```

O status público não pede login:

```bash
curl 'http://localhost:4566/execute-api/alertas/$default/status'
```

Para olhar uma fila sem consumir as mensagens, por exemplo a DLQ:

```bash
curl "http://localhost:4566/_aws/sqs/messages?QueueUrl=http://localhost:4566/000000000000/leituras-dlq"
```

## 3. Testes

```bash
mvn test      # só unitários, rápido
mvn verify    # + integração com PostgreSQL e Floci via Testcontainers (Docker ligado)
mvn -f funcoes/pom.xml verify    # funções Lambda

docker compose up --build -d
bash scripts/ponta-a-ponta.sh    # leitura, alerta, foto, miniatura, relatório e status
```

Precisa de Java 21 e Maven 3.9 (o Maven embutido no IntelliJ também serve).

## 4. Rodar no Kubernetes local

Precisa de Docker, [kind](https://kind.sigs.k8s.io) e [kubectl](https://kubernetes.io/docs/tasks/tools/).

```bash
kind create cluster --config k8s/kind-config.yaml

docker build -t alertas-api:dev .
docker build -t alertas-floci:dev -f infra/floci/Dockerfile --target base .
kind load docker-image alertas-api:dev alertas-floci:dev --name alertas

cp k8s/local/secrets.env.example k8s/local/secrets.env    # edite os valores
kubectl apply -k k8s/local
kubectl -n alertas get pods -w                            # espere ficar 1/1 Running

curl http://localhost:8081/actuator/health/readiness
```

A imagem do Floci leva o Terraform e é grande: carregá-la no kind pode demorar alguns minutos.

É normal a API e o worker reiniciarem algumas vezes na primeira subida: eles tentam conectar antes de o banco e as filas ficarem prontos, e o Kubernetes tenta de novo.

Para o autoscaling (HPA) funcionar, instale o metrics-server. A opção extra é necessária só no kind:

```bash
kubectl apply -f https://github.com/kubernetes-sigs/metrics-server/releases/latest/download/components.yaml
kubectl -n kube-system patch deployment metrics-server --type=json \
  -p '[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]'
```

Para escalar o worker pelo tamanho da fila, instale o [KEDA](https://keda.sh) e aplique o overlay:

```bash
kubectl apply --server-side -f https://github.com/kedacore/keda/releases/download/v2.21.2/keda-2.21.2.yaml
kubectl apply -k k8s/keda
kubectl -n alertas get hpa -w
```

As funções Lambda não são publicadas no kind: lá, as fotos ficam sem miniatura. Para enviar e baixar fotos, deixe aberto `kubectl -n alertas port-forward svc/floci 4566`.

Para apagar tudo: `kind delete cluster --name alertas`.

## 5. Preparar a conta AWS

Leia antes a seção de custos do [roteiro](docs/ROTEIRO.md#custos-na-aws). Depois:

```bash
cd infra/terraform/fase-0-conta
terraform init
terraform apply -var email_alerta=seu@email.com
```

Cria um alerta de custo por e-mail e o repositório de imagens (ECR). Nada aqui fica cobrando por hora.

`infra/terraform/fase-2-eventos` cria as filas, o tópico e o agendamento, também sem custo por hora.

`infra/terraform/fase-3-serverless` cria os buckets, as funções e a API pública. Precisa de uma VPC com o RDS já criado e com autenticação do IAM, do usuário de `infra/banco/usuario-funcoes.sql` e do jar gerado por `mvn -f funcoes/pom.xml package`. Copie `config/prod.tfvars.exemplo` para `config/prod.tfvars`, preencha e rode `terraform apply -var-file=../../../config/prod.tfvars`.

## Onde fica cada coisa

```
src/main/java/br/com/alertas/
  auth/          usuários, login, JWT e regras de acesso
  regiao/        cadastro de regiões
  ocorrencia/    regra principal: registro, filtros e máquina de estados
  sensor/        sensores, leituras e detecção de silêncio
  alerta/        outbox, publicação no SNS e consulta de alertas
  foto/          URLs pré-assinadas de envio e leitura
  relatorio/     link do relatório mensal
  comum/         erros, paginação e acesso ao S3
src/main/resources/db/migration/   esquema do banco (Flyway)
funcoes/                           funções Lambda, sem Spring
scripts/ponta-a-ponta.sh           teste do sistema inteiro
k8s/local/                         manifests do Kubernetes
k8s/keda/                          worker escalado pela fila
infra/floci/                       AWS simulada, criada pelo Terraform abaixo
infra/terraform/                   infraestrutura da AWS e do Floci
config/                            variáveis de dev e modelo de produção
docs/adr/                          decisões de arquitetura
.github/workflows/ci.yml           testes e build a cada push
```
