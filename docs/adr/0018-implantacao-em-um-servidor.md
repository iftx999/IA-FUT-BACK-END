# ADR 0018 · Implantação em um servidor com Docker Compose

- **Data:** 2026-12-10
- **Status:** proposta (falta escolher o servidor e confirmar os limites)

## Contexto

Não havia como pôr o sistema no ar. O limite por endereço de rede (ADR 0017), o HTTPS e o backup dependiam disso. Os dados incluem saúde de atletas, e o volume esperado no começo é de poucos clubes.

## Opções consideradas

1. Um servidor com Docker Compose: barato e simples de operar; se o servidor cair, o sistema cai.
2. Serviços gerenciados de nuvem (banco, containers, fila): mais disponibilidade, com custo mensal maior e dependência do provedor.
3. Kubernetes: complexidade sem retorno neste tamanho.

## Decisão

Opção 1. As imagens servem às outras opções se o volume pedir.

- **Entrada:** o Caddy é o único com portas abertas (80 e 443) e cuida do certificado. Atrás dele, o nginx serve o site, repassa `/api` e aplica os limites. Dois programas porque o Caddy padrão não limita requisições e o nginx não renova certificado.
- **Limite por endereço:** vale o endereço que o Caddy viu, nunca o `X-Forwarded-For` de quem chama. Login e senha: 20 por minuto, com folga de 20. Resto da API: 30 por segundo, com folga de 200.
- **Rede:** banco e fila ficam numa rede sem internet. Métricas e documentação da API não respondem de fora.
- **Segredos:** `.env` gerado com valores aleatórios. Sem eles a composição nem inicia.
- **IA:** opcional e só com o provedor real. O simulado produziria relatório falso para um clube de verdade.
- **Backup:** cópia do banco inteiro, cifrada com AES-256 (`gpg`). A restauração entra em um banco novo, é conferida e só então troca de nome com o atual, que fica guardado.

## Consequências

- Um ponto único de falha. O que entrou depois do último backup se perde se o disco se perder.
- O backup fica no mesmo servidor até alguém decidir para onde copiá-lo (ver `docs/14-implantacao.md`).
- Um clube inteiro costuma sair por um endereço só: se o limite atrapalhar, aumente `LIMITE_SENHA` e `LIMITE_API`.
- Se outro proxy ou CDN entrar na frente do Caddy, é preciso dizer ao Caddy para confiar nele (`trusted_proxies`). Sem isso, todos contariam como um endereço só.
- Atualizar a versão derruba o sistema por alguns segundos; o site avisa.
