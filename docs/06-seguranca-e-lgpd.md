# Segurança e LGPD

Lesão e tratamento são dados de saúde, categoria sensível da LGPD. Este documento reúne as regras que valem para todo o sistema.

## Princípios

- **Dados mínimos:** coletar só o que a função exige.
- **Isolamento por clube:** filtro na aplicação e Row-Level Security no banco. Um clube nunca vê dados de outro.
- **Autorização no back-end:** guards do front só escondem a interface. A decisão real é do servidor.
- **Menor privilégio:** cada perfil acessa só o que precisa.

## Dado de saúde

- Detalhe clínico (diagnóstico, tratamento, exames) só para o perfil MEDICO.
- Demais perfis veem apenas o status do atleta (apto ou indisponível) e a previsão de retorno em nível de data.
- Todo acesso ao detalhe clínico gera registro de auditoria (usuário, atleta, data e hora).
- Dado clínico nunca vai para logs, cache de navegador, respostas de outros módulos, notificações ou prompts de LLM.
- Dados fisiológicos individuais (como frequência cardíaca) seguem a mesma lógica, com acesso para preparação física e gestor.
- Consentimento do atleta e finalidade documentados com o jurídico do clube.

## Autenticação e sessão

- Senhas armazenadas só como hash forte.
- JWT de curta duração, com renovação. Credencial errada não revela qual campo falhou.
- Segredos e chaves por ambiente, fora do repositório.
- Convite e recuperação de senha por link de uso único; limite de tentativas por e-mail; trilha de quem mexeu em cada acesso (ADR 0017).
- Verificação em duas etapas por aplicativo autenticador, que pode ser exigida por perfil (ADR 0019).
- Limite de requisições por endereço de rede no proxy, mais rígido no login e nas senhas; HTTPS e política de segurança de conteúdo (ADR 0018).
- Backup cifrado. A cópia tem dado de saúde: vale o mesmo cuidado do banco, e o prazo de guarda segue a política de retenção.

## Telefone e WhatsApp (T031)

- Telefone só com consentimento do próprio usuário, cifrado no banco (AES-GCM) e mascarado em telas e logs. Ao sair do canal, é descartado.
- A Meta recebe o telefone e o texto do alerta. O texto da autorização e o contrato com a Meta precisam da validação do jurídico.
- O retorno da Meta só é aceito com assinatura válida.

## IA

- O LLM recebe só o necessário: fatos verificados, métricas e status. Nunca dado clínico.
- Logs do serviço de IA sem dado médico e sem segredos.
- Provedor de LLM avaliado quanto a retenção de dados e contrato antes do uso em produção.

## Terceiros e marcas

- Termos de uso e licença de cada fonte de dados são verificados antes da integração. Preferir API e RSS a scraping.
- O escudo é marca registrada: usar apenas o do próprio clube. Para adversários, nome e iniciais em círculo neutro, salvo fonte com licença.

## Auditoria e retenção

- Ações sensíveis ficam em trilha de auditoria.
- Política de retenção e exclusão de dados definida com o jurídico antes de entrar em produção.
- Atleta pode pedir acesso e correção dos próprios dados: cópia e registro do pedido em `docs/15-dados-pessoais.md` (T040).

## Checklist por tarefa

- [ ] A tabela nova tem `clube_id` e RLS?
- [ ] O endpoint verifica o perfil?
- [ ] Algum dado clínico vazaria para log, notificação, outra tela ou LLM?
- [ ] A fonte externa tem licença para esse uso?

## Bibliotecas e imagens de terceiros

- **Versões travadas com hash:** npm (`package-lock.json`) e serviço de IA (`requirements*.txt`, refeitos por `ia-service/travar.sh`). O Maven usa a versão exata do `pom.xml` e do Spring Boot.
- **Ações do CI e imagens Docker** fixadas pelo conteúdo, com a versão ao lado. Etiqueta pode ser trocada: foi o ataque ao `trivy-action` em março de 2026. Exceção: as imagens dos testes do back-end (Testcontainers), descartáveis e sem segredo.
- **Versão nova só com 7 dias ou mais**, no Dependabot e no `travar.sh`. Correção de segurança não espera.
- **O CI falha** com falha alta ou crítica que já tenha correção, nas bibliotecas e nas três imagens que montamos. As imagens do Caddy, do PostgreSQL e do RabbitMQ não são varridas no CI: o Dependabot propõe a troca.
- **Biblioteca nova:** conferir quem publica, licença, dependências e scripts de instalação, e se não dá para ficar sem ela.
