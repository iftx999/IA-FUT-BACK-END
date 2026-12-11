# Usuários e clubes

Decisões e motivos na ADR 0017. Código no módulo `identidade` e em `frontend/src/app/features/{usuarios,login,minha-conta}`.

## Usuários (T037)

| Situação | O que significa |
|---|---|
| Convidado | Recebeu o link e ainda não definiu a senha. Não entra nem recebe alerta |
| Ativo | Acessa o clube com o perfil dado |
| Sem acesso | Desativado ou com o convite cancelado. O que registrou continua |

- O gestor convida, reenvia, corrige nome, muda perfil, encerra e devolve o acesso em **Usuários**. Cada pessoa troca a própria senha em **Minha conta** (clicando no próprio nome, no menu).
- Quem esqueceu a senha usa **Esqueci a senha** na tela de entrar.
- Perfil novo, acesso encerrado ou senha nova derrubam as sessões abertas da pessoa.

## Verificação em duas etapas (T041, ADR 0019)

- Cada pessoa ativa a sua em **Minha conta**, com um aplicativo autenticador, e guarda 10 códigos de recuperação.
- Perdeu o celular: entra com um código de recuperação. Sem eles, outro gestor remove a verificação em **Usuários**.
- Gestor único sem celular e sem códigos: confirme por outro canal que o pedido é dele e rode `java -jar target/backend-*.jar remover-duas-etapas --email=ana@clube.com.br`.
- Para obrigar perfis, use `SEGUNDO_FATOR_PERFIS=MEDICO,GESTOR`. Quem ainda não ativou só vê a tela de ativar.

## Clube novo (T038)

Só por comando, com as mesmas variáveis de ambiente da aplicação (banco, `JWT_SEGREDO`, e-mail e `APP_URL`, o endereço do site que vai no link):

```bash
cd backend && ./mvnw -q package -DskipTests
java -jar target/backend-*.jar criar-clube --time="Fortaleza" --serie=A \
  --gestor="Ana Lima" --email=ana@clube.com.br
```

- `--time` é o nome no cadastro (os 40 times das séries A e B já estão lá). Para um time de fora, acrescente `--sigla=XXX` e ele é criado.
- `--clube="Nome"` dá ao clube um nome diferente do time.
- O convite sai por e-mail e o link aparece no terminal. Quem tiver o link entra como gestor: não deixe a saída em log.
- Saída 0: criado. 1: recusado e nada criado. 2: argumento errado.
- O comando aplica as migrações pendentes, mas não coleta, não avisa ninguém e não abre porta.

## Configuração

| Variável | Padrão | Para quê |
|---|---|---|
| `SPRING_MAIL_HOST`, `_PORT`, `_USERNAME`, `_PASSWORD` | vazio | Servidor de e-mail. Vazio: sem convite nem recuperação |
| `SMTP_EXIGE_TLS` | false | Recusa servidor de e-mail sem cifra. Ligue em produção |
| `ALERTAS_EMAIL_REMETENTE` | `alertas@gestaofutebol.local` | Remetente |
| `APP_URL` | `http://localhost:4200` | Endereço do site nos links |
| `SENHA_TAMANHO_MINIMO` | 10 | De 8 a 64 |
| `CONVITE_VALIDADE`, `RECUPERACAO_VALIDADE` | `PT72H`, `PT1H` | Validade dos links |
| `LOGIN_MAXIMO_TENTATIVAS`, `LOGIN_JANELA` | 10, `PT15M` | Senhas erradas por e-mail |
| `SEGUNDO_FATOR_CHAVE` | vazio | Cifra os segredos das duas etapas (32+ caracteres). Vazia: recurso desligado. Não troque depois |
| `SEGUNDO_FATOR_PERFIS` | vazio | Perfis obrigados a usar, separados por vírgula |
| `CODIGO_MAXIMO_TENTATIVAS`, `CODIGO_JANELA` | 5, `PT15M` | Códigos errados por e-mail |
| `RECUPERACAO_MAXIMO_PEDIDOS`, `CONVITE_MAXIMO_ENVIOS` | 3, 5 | E-mails por hora para o mesmo endereço |
