# Alertas Urbanos

Plataforma de alertas e monitoramento: pessoas e sensores registram ocorrências (nível de rio, qualidade do ar, incidentes urbanos) e operadores acompanham até a solução.

Este repositório está na **fase 1**: API REST em Java com PostgreSQL, rodando em Docker e em Kubernetes local. As próximas fases estão em [docs/ROTEIRO.md](docs/ROTEIRO.md).

**Stack:** Java 21, Spring Boot 4.2, Spring Security (JWT), JPA/Hibernate, Flyway, PostgreSQL 17, Testcontainers, Docker, Kubernetes (kind + Kustomize), Terraform, GitHub Actions.

## 1. Rodar com Docker

Precisa só do Docker.

```bash
docker compose up --build
curl http://localhost:8080/actuator/health/readiness     # {"status":"UP"}
```

Para programar pela IDE: `docker compose up -d db` e rode `AlertasApplication` com o profile `local`.

## 2. Usar a API

| Método e rota | Quem pode | O que faz |
|---|---|---|
| `POST /api/auth/registro` | todos | cria usuário (sempre CIDADAO) |
| `POST /api/auth/login` | todos | devolve o token |
| `GET /api/regioes` | logado | lista regiões |
| `POST /api/regioes` | OPERADOR | cadastra região |
| `POST /api/ocorrencias` | logado | registra ocorrência |
| `GET /api/ocorrencias?regiaoId=&status=&severidade=&pagina=&tamanho=` | logado | lista com filtros |
| `GET /api/ocorrencias/{id}` | logado | busca uma |
| `PATCH /api/ocorrencias/{id}/status` | OPERADOR | muda o status |

Exemplo no Bash (no Windows, use o Git Bash ou o WSL). No Compose, o operador de desenvolvimento já existe:

```bash
API=http://localhost:8080
TOKEN=$(curl -s $API/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"operador@local.dev","senha":"operador123"}' | sed 's/.*"token":"\([^"]*\)".*/\1/')

curl -s $API/api/regioes -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"nome":"Zona Leste","uf":"SP"}'
```

## 3. Testes

```bash
mvn test      # só unitários, rápido
mvn verify    # + integração com PostgreSQL real via Testcontainers (Docker ligado)
```

Precisa de Java 21 e Maven 3.9 (o Maven embutido no IntelliJ também serve).

## 4. Rodar no Kubernetes local

Precisa de Docker, [kind](https://kind.sigs.k8s.io) e [kubectl](https://kubernetes.io/docs/tasks/tools/).

```bash
kind create cluster --config k8s/kind-config.yaml

docker build -t alertas-api:dev .
kind load docker-image alertas-api:dev --name alertas

cp k8s/local/secrets.env.example k8s/local/secrets.env    # edite os valores
kubectl apply -k k8s/local
kubectl -n alertas get pods -w                            # espere ficar 1/1 Running

curl http://localhost:8081/actuator/health/readiness
```

É normal a API reiniciar uma ou duas vezes na primeira subida: ela tenta conectar antes de o banco ficar pronto, e o Kubernetes tenta de novo.

Para o autoscaling (HPA) funcionar, instale o metrics-server. A opção extra é necessária só no kind:

```bash
kubectl apply -f https://github.com/kubernetes-sigs/metrics-server/releases/latest/download/components.yaml
kubectl -n kube-system patch deployment metrics-server --type=json \
  -p '[{"op":"add","path":"/spec/template/spec/containers/0/args/-","value":"--kubelet-insecure-tls"}]'
```

Para apagar tudo: `kind delete cluster --name alertas`.

## 5. Preparar a conta AWS

Leia antes a seção de custos do [roteiro](docs/ROTEIRO.md#custos-na-aws). Depois:

```bash
cd infra/terraform/fase-0-conta
terraform init
terraform apply -var email_alerta=seu@email.com
```

Cria um alerta de custo por e-mail e o repositório de imagens (ECR). Nada aqui fica cobrando por hora.

## Onde fica cada coisa

```
src/main/java/br/com/alertas/
  auth/          usuários, login, JWT e regras de acesso
  regiao/        cadastro de regiões
  ocorrencia/    regra principal: registro, filtros e máquina de estados
  comum/         tratamento de erros e paginação
src/main/resources/db/migration/   esquema do banco (Flyway)
k8s/local/                         manifests do Kubernetes
infra/terraform/                   infraestrutura da AWS
.github/workflows/ci.yml           testes e build a cada push
```
