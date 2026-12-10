# 12. Campo tático

A escalação por formação é da T009, o campo do adversário é da T029 (`docs/04-ia-adversario.md`) e o que está aqui é da T034.

## Versões A e B

Cada partida aceita duas versões da escalação. Só uma é a **do jogo** (`principal`): a primeira salva, até alguém escolher a outra em "Usar a versão B no jogo".

Só a versão do jogo conta para:

- minutos jogados, carga e fadiga (`PartidasParaMinutosJdbc`);
- cruzamento com o elenco no relatório do adversário (`CruzamentoServico`);
- "jogo anterior" na comparação do próximo jogo.

O banco garante uma só principal por partida (`uq_escalacao_principal`). Consulta nova em SQL na tabela `escalacao` precisa filtrar `principal`.

Trocar de versão na tela não perde a edição da outra. A comparação é sempre da A para a B: quem só está numa delas e quem muda de função ou de lugar. Diferença menor que 3% do campo não conta como mudança.

## Posição livre

As coordenadas são porcentagens do campo, iguais às das vagas: `x` da lateral esquerda (0) à direita (100), `y` do próprio gol (0) ao gol adversário (100), com duas casas. Assim a posição é a mesma em qualquer tela.

- A posição é da **vaga**: quem entra no lugar do atleta herda o ponto.
- Vaga sem posição livre fica no lugar da formação. Trocar a formação limpa as posições livres.
- A tela mantém 4% de margem para o atleta não sair do desenho. O servidor aceita de 0 a 100.

## Setas

A seta é do **atleta** e sai de onde ele está. Só o destino é gravado. Se o atleta muda de lugar, a seta vai junto. Se deixa de ser titular, a seta some.

| Função | Desenho |
|---|---|
| Deslocamento | linha contínua com flecha |
| Apoio | linha tracejada com flecha |
| Marcação | linha pontilhada com barra no fim |

O limite por versão é `gf.tatica.maximo-setas` (`TATICA_MAXIMO_SETAS`, padrão 30).

Mouse, toque e caneta usam os mesmos eventos de ponteiro. No teclado: Enter no atleta cria a seta, as teclas de direção movem o atleta ou a ponta (com Shift, de 5 em 5) e Delete remove.

## Modo "e se"

Guarda a escalação de antes e mostra, a cada mudança, quantos escalados (titulares e banco) estão indisponíveis, pendurados, em retorno ou com fadiga alta, quais avisos aparecem e quem deixa de ter aviso. Nada vai para o servidor até "Confirmar e salvar". "Descartar" volta ao que estava, inclusive ao que ainda não tinha sido salvo.

Usa só status e nível de fadiga, sem dado clínico. Não prevê resultado nem sugere time.

## Exportar imagem

O PNG é gerado no navegador. No celular abre o menu de compartilhar; onde não houver, baixa o arquivo. Como a imagem sai do clube, leva só nome, posição e setas: nada de status, cartões ou fadiga. Com as setas escondidas, a imagem sai sem elas.

## API

- `GET /api/v1/partidas/{id}/escalacao`: `atual` (a do jogo), `versoes`, `anterior` e os limites.
- `PUT /api/v1/partidas/{id}/escalacao?versao=A|B`: grava uma versão inteira (time, posições e setas). GESTOR e COMISSAO_TECNICA.
- `PUT /api/v1/partidas/{id}/escalacao/versao-do-jogo?versao=A|B`: escolhe a do jogo. GESTOR e COMISSAO_TECNICA.
