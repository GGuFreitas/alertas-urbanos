# ADR 3: foto enviada direto ao S3

**Situação:** aceita

## Contexto
Fotos têm alguns megabytes. Se passassem pela API, cada envio ocuparia memória e uma thread dela durante todo o upload.

## Decisão
A API confere a permissão e devolve uma URL pré-assinada, válida por 10 minutos. O cliente envia direto ao S3, que dispara a Lambda de miniatura.

Tipo e tamanho fazem parte da assinatura: o S3 recusa um envio diferente do que foi autorizado.

A miniatura vai para **outro** bucket. No mesmo, ela dispararia a função de novo, sem fim.

## Consequências
- A API não sente o tamanho das fotos.
- Quem tem a URL usa a URL, sem login, até ela expirar.
- A API não sabe quando o envio terminou. Ela lista os buckets a cada consulta para saber o que já existe.
- Quem pede a URL e desiste deixa um registro sem foto.
- O tipo é o que o cliente declarou. Quem confere o conteúdo é a função, ao abrir a imagem.
- A miniatura ignora a orientação gravada pela câmera (EXIF), então algumas fotos podem sair giradas.
