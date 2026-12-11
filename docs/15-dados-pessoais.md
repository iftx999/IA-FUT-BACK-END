# Dados pessoais do atleta

O atleta pode pedir para ver ou corrigir o que o clube guarda sobre ele (LGPD, art. 18). Código no módulo `privacidade` e em `frontend/src/app/features/privacidade`.

## Como atender um pedido

1. O gestor registra o pedido em **Dados pessoais**, com a data em que chegou. O prazo conta desse dia.
2. Pedido de cópia: o gestor abre a cópia e imprime ou salva em PDF. O médico faz o mesmo com a parte de saúde, pelo acesso dele.
3. Pedido de correção: quem cuida do dado corrige na tela de origem (cadastro, contrato, carga, departamento médico).
4. O gestor conclui com a resposta dada. Depois disso o pedido não muda mais, nem pelo banco.

Serve também para quem já saiu do clube: o atleta inativo continua na lista.

## Quem vê o quê

| Perfil | Cópia | Pedidos |
|---|---|---|
| Gestor | Tudo, menos lesões e tratamentos | Registra e conclui |
| Médico | Só lesões e tratamentos; a leitura entra na trilha de acesso | Só consulta |
| Outros | Nada | Nada |

A cópia diz o que ficou de fora: a parte de saúde, os relatórios de adversário que citam o atleta e os backups.

## Tabela nova com dado de atleta

O módulo dono da tabela implementa `DadosDoAtleta` e a declara em `tabelas()`. O teste `CoberturaDosDadosDoAtletaIT` falha se uma tabela com chave para `atleta` ficar sem dono. Referência sem chave estrangeira (como `fato_verificado.entidade_id`) o teste não enxerga: inclua à mão. Dado clínico nunca passa por essa porta.

## Configuração

| Variável | Padrão | Para quê |
|---|---|---|
| `PRIVACIDADE_PRAZO_DO_PEDIDO_DIAS` | 15 | Dias corridos para responder. Mudar não mexe nos pedidos já registrados |

## Em aberto, com o jurídico

- Prazo: 15 dias é o da LGPD (art. 19, II) para a declaração completa; para correção foi adotado o mesmo.
- Exclusão, anonimização e prazo de guarda.
- Texto de consentimento do atleta e base legal de cada grupo de dados.
