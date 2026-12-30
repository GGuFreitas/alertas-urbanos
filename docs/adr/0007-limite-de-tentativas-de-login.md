# ADR 7: limite de tentativas de login

**Situação:** aceita

## Contexto
O login aceitava tentativas sem fim, o que permite adivinhar senhas. A API roda com 2 ou mais réplicas, então um contador na memória de cada uma multiplicaria o limite.

## Decisão
Contar as tentativas no PostgreSQL, em janelas de 15 minutos:

| Conta por | Limite | Para quê |
|---|---|---|
| e-mail + IP | 5 | alguém insistindo em uma conta |
| IP | 50 | alguém testando uma senha comum em muitas contas |

Passou do limite, a resposta é 429 com `Retry-After`, até para a senha certa. A soma vem antes de conferir a senha, em um comando atômico: contar depois deixaria passar uma rajada simultânea. Acertar zera a contagem da conta.

## Consequências
- Ninguém tranca a conta de outra pessoa só por saber o e-mail dela.
- Um ataque com milhares de IPs contra uma conta ainda passa. Contra isso, o caminho é um segundo fator ou o AWS WAF.
- Cada login faz algumas escritas a mais no banco. É pouco perto do custo do BCrypt.
- A tabela guarda só o hash das chaves, e o worker apaga as vencidas todo dia.
- Em IPv6, o bloco /64 inteiro conta como um endereço.
- **O IP precisa chegar certo.** Atrás de um load balancer, ele vem do cabeçalho `X-Forwarded-For`, aceito só de endereços de rede privada. Se o balanceador tiver IP público, o limite passa a valer para todos os usuários juntos.
- No kind, o NodePort pode trocar o IP de origem pelo de um nó, com o mesmo efeito.

## Quando rever
Quando houver Redis (fase 4), o contador pode ir para lá, com expiração automática.
