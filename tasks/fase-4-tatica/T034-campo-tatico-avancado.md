# T034 · Campo tático avançado

- **Fase:** 4
- **Depende de:** T009, T029
- **Status:** concluída (falta o CI verde)

## Contexto

O campo da fase 1 monta a escalação por formação. A comissão técnica pode querer mais liberdade para desenhar e simular.

## Objetivo

Ampliar o campo com posicionamento livre, setas de movimentação, versões e modo "e se".

## Escopo

- **Posicionamento livre:** arrastar o atleta para qualquer ponto do campo, não só para as posições da formação. Guardar coordenadas relativas ao campo.
- **Setas de movimentação:** desenhar deslocamentos e funções táticas (por exemplo, lateral que apoia, volante que marca). Setas ligadas a um atleta e salvas com a escalação.
- **Várias versões por jogo:** escalação A e B, com comparação lado a lado.
- **Modo "e se":** simular a escalação e ver na hora quem fica pendurado, com fadiga alta ou indisponível, e como isso muda os avisos. A simulação não grava nada até a comissão confirmar.
- Exportar a escalação e as setas em imagem para compartilhar.
- Funciona no celular com gestos de toque. Camadas para mostrar ou esconder setas.
- Permissões: edição só GESTOR e COMISSAO_TECNICA.

## Fora de escopo

- Animação de jogadas, importação de vídeo, sugestão automática de tática.

## Critérios de aceite

- [x] Posições livres e setas são salvas e reabertas corretamente.
- [x] A comparação A e B mostra as diferenças de atletas e posições.
- [x] O modo "e se" mostra os avisos sem alterar a escalação salva.
- [x] Imagem exportada reproduz o campo com setas.
- [x] Usável por toque no celular.

## Testes

- Unitários da normalização de coordenadas e das regras do modo "e se".
- Ponta a ponta (Playwright): desenhar, salvar, comparar versões e simular.

## Definição de pronto

Critérios marcados e telas verificadas em celular e computador.

## Notas da implementação

- Detalhes em `docs/12-campo-tatico.md`.
- **Versão do jogo:** a tarefa não dizia qual das versões vale para o resto do sistema. Só uma é a do jogo, e minutos, fadiga e relatório do adversário leem apenas ela.
- **Premissas a confirmar:** duas versões por jogo, 30 setas por versão e três tipos de seta (registrado no README, "Decisões em aberto").
- **Imagem exportada:** sem status, cartões nem fadiga, porque ela sai do clube.
- O toque é testado com eventos de toque reais no Chrome em tamanho de celular, não num aparelho físico. O menu de compartilhar do celular não é coberto pelos testes (o navegador de teste não tem).
