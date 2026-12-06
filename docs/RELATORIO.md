# Relatório — Desafio SDD

**Aluno:** Maíra Cristina Nascimento Assis (nome correto da autora; os commits históricos usam a identidade Git configurada anteriormente, "Maira (Cristina) Nascimeto Assis", visível no `git log`) · **Repositório:** https://github.com/MairaCNA1/sdd-desafio (`git remote -v`; se o fork é público: não verificado aqui) · **Data:** 2026-12-06

> Isto não é redação. São **evidências**. Toda afirmação deve vir acompanhada de
> arquivo, hash de commit ou trecho de sessão exportada. Um parágrafo bonito sem
> evidência vale menos que uma frase curta com um hash.
>
> Vale 20 dos 100 pontos, e é a seção que mais separa notas.

**Como ler este relatório.** Cada afirmação cita um arquivo, uma linha ou um hash. Onde não há
evidência no repositório, está escrito **"não registrado nas evidências disponíveis"**, com o que seria
preciso para comprovar. Este texto foi preenchido pelo agente (Claude Code) a pedido da autora, sem
inventar tempos, sessões, decisões ou erros; as reflexões pessoais continuam para a autora. A única
sessão exportada em `docs/sessions/` é `01-preparacao-ambiente.txt` (preparação do ambiente, sem
implementação): as sessões de especificação, implementação e envelope **não foram exportadas** (ver
"Pendências").

---

## Delegação

*O que você fez, o que o Claude fez, e por que dividiu assim.*

**A divisão** (a coluna "Evidência" diz de onde vem; o que é inferência está marcado):

| Atividade | Quem | Evidência |
|---|---|---|
| Identificar ambiguidades | Agente propõe, autora revisa. 39 ambiguidades na spec 2.0 (AMB-001 a AMB-039: 22 do Desafio 1 e 17 do envelope). | `DECISIONS.md` D-001 ("o Claude deixou duas lacunas explicitamente marcadas"), D-002 ("o Claude listou ... sete comportamentos"), D-004 (gatilho: revisão da T-018 pelo `sdd-reviewer`). |
| Decidir as ambiguidades | **Autora** nas D-001 a D-004 ("Decisão (autor, 2026-12-0N)"). No envelope, a autora autorizou o agente a decidir o que não mudasse materialmente o contrato; as decisões do agente estão listadas e são reversíveis. | `DECISIONS.md` D-001 (confirmações do autor), D-003 e D-004 (opção escolhida pelo autor); D-005 e D-006: "Decisões tomadas pelo agente de implementação" (AMB-025, 026, 030, 031, 033, 036, 039, T-033, T-036, auditoria final). |
| Escrever a spec | Redação pelo agente, aprovação pela autora (inferido: D-001 chama a 1.0 de "primeiro rascunho completo" do Claude). | Commits `9c75891` (spec 1.1) e `7e5b1a9` (1.2) e `spec.md:3` ("Aprovada ... autorizada pelo autor em 2026-12-06" para a 2.0). |
| Desenhar a arquitetura | Agente propõe (`plan.md`), autora aprova. | `b40322a` "aprova planejamento"; D-002 (a revisão do plano gerou as decisões PD-1 a PD-7). |
| Implementar | Agente, pela skill `executar-sdd`, uma task por vez; os commits saem na identidade Git da autora (o `git log` não distingue quem digitou o comando: inferido do padrão "código + registro no `tasks.md` com 0 a 1 minuto de diferença"). | `.claude/skills/executar-sdd/SKILL.md` (passos 10 a 12: commit e registro de hash); `git log --format='%h %ad %s'`. |
| Escrever testes | Agente. Os resultados esperados dos arquivos de ponta a ponta foram escritos à mão a partir das tabelas da spec. | `src/test/resources/exemplo-oficial-esperado.json`, `envelope-esperado.json`, `envelope-cc-desconhecido-esperado.json`, `exemplo-oficial-v4-esperado.json` (campo `_origem`: "Escrito à mão a partir da tabela ... Nunca gerado pelo programa"). |
| Absorver o envelope | Agente, sob autorização explícita da autora; a autora colocou os 5 arquivos do envelope em `exemplos/envelope/` (informação da sessão atual, **ainda não exportada**). | Commits `c2d5dfd`, `9ad4a7e`, `e4bf5af`, `3e3cf94`, `4caa160`. |

**Onde deleguei e me arrependi:** nas decisões de comportamento que a spec não cobria no envelope. Deleguei
ao agente a decisão de AMB-025, 030, 031, 033, 036, 039 e do caso da conversão que dá zero (`DECISIONS.md`,
D-005 e D-006, "Decisões tomadas pelo agente de implementação"). Duas consequências verificáveis: a AMB-025
segue "a confirmar com o financeiro" e a spec 2.0 já constava como "Aprovada"; e o caso da conversão que dá
zero ficou só no código e no teste até a auditoria final (Caso 1). Deleguei também os commits do Desafio 2,
feitos em lote no fim (`c2d5dfd`, `e4bf5af`, `3e3cf94`, `4caa160`), e o histórico perdeu a ordem spec →
tasks → código (ver "O envelope").

**Onde não deleguei e deveria ter delegado:** não há registro de uma delegação específica que faltou. O
que as evidências permitem dizer: a conferência independente do estado final (auditoria com o
`sdd-reviewer`) só aconteceu ao fim e foi pedida por mim; ela achou o P1 que três revisões por task não
acharam. Delegá-la também por fase, e não só no fim, teria antecipado esse achado. É uma leitura
das evidências, não um fato registrado em sessão.

**Usei subagentes / skills / MCP / hooks?**
- **Subagente:** sim, `sdd-reviewer` (`.claude/agents/sdd-reviewer.md`, commit `4e4c69f`, 2026-12-05 17:34).
  Só lê (`tools: Read, Grep, Glob`), devolve APROVADO / CORREÇÕES NECESSÁRIAS / BLOQUEADO. Foi chamado a
  cada task. Efeitos registrados: D-004 (gatilho: revisão da T-018), decisões da T-033 e a AMB-039 ("por
  parecer do `sdd-reviewer`", `DECISIONS.md`), e a lacuna encontrada na auditoria final (Caso 1 abaixo).
  Limite: usa o mesmo modelo do agente (`model: inherit`), então a independência é parcial; os pareceres
  **não estão exportados**, só os seus efeitos nos commits e no `DECISIONS.md`.
- **Skill:** sim, `executar-sdd` (`.claude/skills/executar-sdd/SKILL.md`, mesmo commit): fluxo task → teste →
  revisor → commit → registro no `tasks.md`.
- **Hooks:** nenhum configurado no repositório (`git ls-files` não lista `settings*.json`).
- **MCP:** nenhum configurado no repositório.
- **Valeu a pena?** Pelas evidências acima, o revisor encontrou lacunas que viraram decisões registradas
  (D-004, T-033, AMB-039, auditoria final). Se evitou algum erro que passaria despercebido: não há como
  medir sem o contrafactual.

---

## Descrição

*Como você transformou requisito ambíguo em requisito verificável.*

Caso escolhido: **consistência da condição de viagem na hospedagem** (RN-006, AMB-009, D-004).

**Versão 1** (spec 1.3, `AMB-009`; o rascunho 1.0 nunca foi commitado, como diz a D-001, então esta é a
primeira versão recuperável do Git):
> ```
> Decisão: o grupo é formado pelas despesas de mesma categoria e data que chegaram ao passo 5 da seção 8
> (ou seja, ainda elegíveis); se a condição de viagem divergir dentro do grupo, ele é recusado por
> inteiro com `VIAGEM_INCONSISTENTE` até a entrada ser corrigida.
> Justificativa: não há como saber qual declaração está certa, e pagar qualquer uma seria apostar; recusar
> obriga a corrigir a fonte. Despesas já recusadas por outro motivo não participam do saldo e, portanto,
> não precisam concordar com ele.
> ```

**Versão final** (spec 1.4, mesma AMB-009, commit `3ad51df`):
> ```
> Decisão: o grupo é formado pelas despesas de mesma categoria e data que chegaram ao passo 5 da seção 8
> (ou seja, ainda elegíveis), de qualquer categoria, inclusive hospedagem (D-004); se a condição de viagem
> divergir dentro do grupo, ele é recusado por inteiro com `VIAGEM_INCONSISTENTE` até a entrada ser
> corrigida.
> Justificativa: ... Na hospedagem não há saldo compartilhado (AMB-017), mas a regra vale do mesmo modo:
> o texto da política não faz exceção ...
> ```
Mais uma linha na tabela 7.2 ("Hospedagens do mesmo dia em conflito de viagem") e um aceite na RN-006.

**O que estava ambíguo:** a justificativa da AMB-009 só falava de saldo compartilhado, e a hospedagem não
tem saldo compartilhado (AMB-017). Ficava em aberto se duas hospedagens da mesma data precisavam concordar
sobre `em_viagem`. A decisão tem duas opções documentadas (A: vale para todas; B: só onde há saldo) em
`DECISIONS.md` D-004; a **autora escolheu a A** em 2026-12-05.

**Como percebi:** pela revisão da T-018 feita pelo `sdd-reviewer` (D-004, "Gatilho"). A implementação da
T-018 (`6185206`, 19:58) já agrupava todas as categorias, por leitura literal do texto; a spec foi
esclarecida depois (`3ad51df`, 20:21), então aqui o código veio antes do esclarecimento da spec, e a D-004
registra isso.

**Commit da mudança:** `3ad51df` (spec 1.4 + D-004); teste com a tag `D-004`: `b33fe1d`.

---

## Discernimento

*Onde o Claude errou e você pegou.*

> **Sem um caso concreto e verificável, esta seção vale zero.** Não existe projeto
> de dois dias em que o modelo acertou tudo. A ausência do caso não prova que o
> modelo foi perfeito — prova que ninguém estava conferindo.

### Caso 1 — o código decidiu um detalhe de contrato que a spec não dizia

**O que ele propôs:** na T-036 (`e4bf5af`), para uma despesa em moeda estrangeira que **converte para
zero** (0,01 USD × taxa 0,10) ou tem **valor zero** (0,004 EUR), o agente implementou saída com
`valor_original` **nulo**, `moeda` e `valor_na_moeda` preenchidos e `taxa_cambio` e `data_cotacao` nulos
(`ValoresDeRecusa.semConversao()`), e escreveu o teste `Rn015MoedaEConversaoTest.zero()` com
`assertNull(a.valorOriginal())`.

**Por que estava errado:** a spec 2.0 só dizia nulo para despesa "recusada **antes de a conversão
acontecer**" (4.2 e AMB-035). No caso "converte para zero" a conversão aconteceu, e o zero em `BRL` sai com
`valor_original` 0,00 (RN-012). O comportamento existia só no código e no teste, contra a regra do projeto
"toda regra de negócio vive na spec" (`CLAUDE.md`). Era uma decisão de contrato tomada fora da spec, e o
teste do mesmo agente apenas fixou o que o código fazia.

**Como eu detectei:** a lacuna **não foi detectada na implementação**: as duas revisões da T-036 e a
revisão da T-039 aprovaram. Foi detectada na **auditoria final**, que a autora pediu (pedido de auditoria
completa antes dos commits, com nova revisão do `sdd-reviewer` sobre o estado exato). O revisor listou o
caso como P1 ("Spec omissa sobre `valor_original` quando a conversão dá zero"). A autora não apontou esse
caso por conta própria, até onde as evidências mostram.

**O que eu fiz:** decidi o comportamento pelo princípio que a spec já usava (nulo quando o valor em reais
não existe; aqui 0,00 seria um resíduo de arredondamento) e **escrevi a spec antes de mexer em teste**:
spec 4.2, AMB-035 e duas linhas da tabela 7.3.4, mais a linha "(auditoria final)" no `DECISIONS.md`
(linha 88), marcada como decisão do agente e reversível. O código não mudou; o teste só ganhou
asserções (`moeda`, `valor_na_moeda`, taxa e data nulas). Nenhum resultado esperado foi alterado.
Commits: spec e decisões em `c2d5dfd`; código e teste em `e4bf5af`.

**Onde está a evidência:** `specs/001-motor-reembolso/DECISIONS.md` (linha "(auditoria final)"),
`spec.md` (4.2, AMB-035, 7.3.4), `src/test/java/reembolso/nucleo/Rn015MoedaEConversaoTest.java` (método
`zero`). Trecho de sessão: não registrado nas evidências disponíveis; para comprovar, exportar a sessão
da auditoria final com `/export` para `docs/sessions/`.

### Caso 2 *(opcional)*

**Padrão que eu notei:** o agente erra mais em **bordas de entrada e saída que a spec não cobre**, e as
decide no código ou no plano antes de a spec dizer. Ocorrências registradas no repositório:
- **D-003** (limite de tamanho de números): o plano 1.2 e a T-006 (`aac4437`, "rejeita ... numero grande
  demais no leitor") tratavam número enorme como arquivo ilegível. Um teste descartável em Java 21
  mostrou `ArithmeticException` e `NumberFormatException` com `1E999999999`, `1E-2147483648` (D-003,
  "Gatilho"); a correção exigiu spec 1.3 (`3e831e9`), leitor por tokens (`66e1b22`) e mudou a DT-003 e a
  DT-012. Quem detectou: não registrado nas evidências disponíveis.
- **AMB-039** e as decisões da **T-033**: nasceram de pareceres do `sdd-reviewer` (`DECISIONS.md`).
- **Erros pequenos de comando e de registro**, corrigidos em commits próprios: `b74cf95` (sintaxe do
  `-Dtest` errada em quatro tasks), `dce86a7` (critérios da T-010), `bb083b7` (hash da T-016 faltando),
  `986461e` (`DisplayName` da T-023, "segunda revisao").

O sinal de alerta que isso gera: quando o agente diz "a spec não cobre, então fiz assim", conferir se o
comportamento está em `spec.md` antes de aceitar o teste.

---

## Diligência

*O que você verificou antes de aceitar.*

**Meu procedimento de verificação:** o que o repositório comprova do processo (não do que a autora fez em
cada diff):
1. Revisão por task com o `sdd-reviewer` antes do commit (skill `executar-sdd`, passo 8). Para a T-031, o
   `tasks.md` registra "`sdd-reviewer` APROVADO na 2ª revisão". Os pareceres das demais não foram salvos.
2. Resultados esperados dos arquivos de ponta a ponta escritos à mão a partir das tabelas da spec
   (`_origem` em cada JSON de `src/test/resources`), em vez de gerados pelo programa.
3. Teste de propriedades sobre 300 arquivos com semente fixa (`639e5e2`, T-029) e varredura da tabela
   7.2, um teste por linha (`41399d4`, T-028).
4. Auditoria final independente do estado exato do working tree, com novo parecer após cada correção,
   até APROVADO; a autora também exigiu nova revisão depois de uma tag de teste adicionada após o parecer
   anterior da T-040.
5. Execução do jar real com os arquivos do envelope, valores conferidos contra a spec (evidência na T-040
   do `tasks.md`).

O que **o autor** de fato fazia ao receber cada diff: não registrado nas evidências disponíveis (reflexão
da autora; para comprovar: exportar as sessões).

**Li o diff inteiro em que porcentagem das entregas?** Não registrado nas evidências disponíveis (nenhum
arquivo guarda essa medida). Referência de tamanho, do `git diff 26e559d HEAD --stat` do envelope: 63
arquivos, +4979/−410; o diff de código e testes tem 51 arquivos.

**O que aceitei sem verificar direito, e o que me custou:** não registrado como autocrítica da autora.
Fato verificável de custo: o Caso 1 passou por três revisões antes de ser pego, e foi corrigido na
auditoria final, ainda antes dos commits, sem retrabalho de código.

**Testes: quem escreveu, e como você sabe que eles testam a coisa certa?** O mesmo agente escreveu código
e testes. Mitigações verificáveis: valores esperados de ponta a ponta vêm das tabelas da spec e foram
escritos à mão; as tags `@Tag("RN-0NN")` e `@Tag("AMB-0NN")` ligam teste a regra; o revisor conferiu os
valores contra a spec (por exemplo, refez à mão os casos e-002 a e-005 e f-004 na auditoria final). O
limite está no Caso 1: um teste do mesmo autor pode fixar o que o código faz, mesmo quando a spec não diz.

---

## O envelope

*A mudança de requisito do Dia 2.*

**Quantos arquivos toquei na mão:** não registrado nas evidências disponíveis. O que a sessão atual
(não exportada) mostra: a autora colocou os 5 arquivos do envelope em `exemplos/envelope/` e autorizou
cada etapa; os demais arquivos do diff foram editados pelo agente. Para comprovar edições manuais: exportar
as sessões e conferir o histórico local do editor.

**Quanto tempo levou:** tempo ativo não registrado. Só há tempos de commit, que não medem trabalho:
- Desafio 2: primeiro commit `e1330b3` às 10:01 e último `4caa160` às 13:13 de 2026-12-06 (3h12 de
  relógio entre os dois; o trabalho anterior ao primeiro commit não tem registro).
- Desafio 1, para comparação: `303914b` (T-001, 2026-12-05 15:50) a `26e559d` (T-030, 21:47), 5h57 de relógio.

**Diff de absorção:** `git diff 26e559d HEAD --stat` (26e559d é o último commit do Desafio 1):
**63 arquivos, +4979/−410 linhas**. Por área:

| Área | Arquivos | Linhas |
|---|---|---|
| `src/main` | 30 (9 novos, 21 alterados) | +1268/−295 |
| `src/test` | 21 (15 novos, incluindo 3 JSON esperados; 6 alterados) | +2490/−11 |
| `specs/` | 4 | +865/−80 |
| `exemplos/envelope/` | 5 | +285/−0 |
| `README.md`, `CLAUDE.md`, este relatório | 3 | +71/−24 (no commit `3e3cf94`; este texto ainda não commitado) |

**Absorveu de graça:**
- A ordem das regras já morava num só lugar (DT-001): a conversão de moeda entrou como **uma linha** na
  `PassagemA` (`/* 1c' conversão (RN-015) */`, `PassagemA.java:100`), sem mexer nas outras etapas.
- O leitor por tokens do Jackson virou `JsonBruto` e serviu também aos arquivos de política e de câmbio.
- O exemplo oficial (seção 7.1) e a tabela 7.2 seguiram iguais: sem `--politica` e sem `--cambio` o programa
  produz a saída da 1.4 (`ExemploOficialTest`, `Tabela72VariacoesTest`; spec AMB-036 e AMB-037).
- **846 testes do Desafio 1** continuam passando; nos 4 testes antigos que mudaram, foram removidas **11
  linhas** no total (`git diff 26e559d HEAD -U0 -- src/test`): a constante de uso do `CliTest`, a lista de
  códigos do `ModeloTest`, o teste "nome e centro_custo não têm efeito" do `LeitorDeEntradaTest` e duas
  linhas de construção em `ElegivelDeTeste`. Nenhuma remove asserção de valor monetário ou de status.
  `PropriedadesGeraisTest` e `Rn009CategoriasTest` só ganharam linhas.

**Resistiu:**
- A `Politica` tinha três limites fixos e virou um mapa de `RegraDeCategoria` (`Periodicidade` DIA ou DIARIA),
  com a classe nova `PoliticaDeReembolso` (padrão e tabela por centro). A DT-005 ("política em objeto no
  código, não em arquivo") foi **substituída** pela DT-013.
- `Codigo`, `Despesa` e `ResultadoDespesa` ganharam componentes; construtores antigos foram mantidos por
  compatibilidade (`Despesa.java:59`, `Politica.java:62`, `ResultadoDespesa.java:48`, `EntradaBruta.java:40`,
  `DespesaBruta.java:40`), e é por isso que o diff de testes antigos é tão pequeno.
- A D-002 (confirmação 2: "`centro_custo` é informativo, não é lido nem validado") foi **invalidada** pela
  D-005: com arquivo de política o centro escolhe a tabela.
- O `CLAUDE.md` proibia arquivo de configuração da política; foi alterado em `e1330b3` antes do trabalho.

**Ordem em que fiz:** a documentação diz spec 2.0 → `DECISIONS.md` (D-005, D-006) → tasks T-031 a T-040 →
`plan.md` 1.4 → código, uma task por vez (`tasks.md`, "Base desta fase"). **O histórico do Git não prova
essa ordem**: os commits do Desafio 2 foram feitos em lote no fim: `c2d5dfd` (spec, decisões e plano, 12:11),
`9ad4a7e` (envelope, 12:11), `e4bf5af` (código e testes, 12:12), `3e3cf94` (documentação, 12:12) e `4caa160`
(o `tasks.md` inteiro, 13:13). Spec e código estão separados por **um minuto** de commit, e o `tasks.md` foi
commitado por último apesar de escrito antes do código. No Desafio 1, ao contrário, a ordem aparece nos
timestamps: spec `9c75891` (12-01) e `7e5b1a9` (12-04), plano `b40322a` (12-04 19:16), tasks `da7c76d`
(12-04 19:57), código `303914b` (12-05 15:50). Os commits foram feitos pelo agente a pedido explícito da
autora, na identidade Git dela.

**Se eu tivesse escrito a spec original sabendo desta mudança:** não registrado como reflexão da autora.
Fatos do repositório que apontam o que mudaria: (1) a D-002 declarou `centro_custo` informativo e a D-005 teve
de revertê-la; (2) a DT-005 fixou a política no código e teve de ser substituída; (3) a spec 1.4 não previa
`moeda` nem um código de motivo para dado que falta fora da entrada (`COTACAO_INDISPONIVEL`, D-006).

**O que a spec me poupou, em concreto:** as 16 regras e 39 ambiguidades deram critério objetivo para decidir
o envelope sem reabrir o Desafio 1: nenhum resultado esperado do exemplo oficial mudou (seção 7.1), o
`DECISIONS.md` listou exatamente o que a mudança invalidava (D-005, D-006, "O que isso invalidou") e as 10
tasks novas (T-031 a T-040) herdaram o formato "Atende / Concluída quando / Verificar" das 30 anteriores.

---

## Fechamento

**Para qual tamanho de projeto isto valeu a pena?** Não registrado nas evidências disponíveis (reflexão da
autora).

**Para qual não valeria?** Não registrado nas evidências disponíveis (reflexão da autora).

**O que eu faria diferente**, com base nos fatos desta execução:
1. Commitaria por task e por fase, na ordem spec → tasks → código. No Desafio 2 os commits saíram em lote
   (`c2d5dfd` 12:11, `e4bf5af` 12:12), e o Git não prova a ordem.
2. Commitaria o `tasks.md` junto com cada fase: o da Fase 6 só entrou em `4caa160`, depois de tudo.
3. Exportaria cada sessão com `/export` para `docs/sessions/` ao terminar: hoje só existe a 01, e os
   Casos 1 e 2 ficam sem trecho de sessão.
4. Só marcaria a spec 2.0 como "Aprovada" depois de confirmar a AMB-025 com o financeiro.
5. Pediria a auditoria independente também ao fim de cada fase, não só no final.

**A coisa mais desconfortável que aprendi sobre como eu trabalho com IA:** que o agente e o seu revisor
usam o mesmo modelo (`model: inherit`) e que as revisões aprovaram três vezes algo que só a auditoria final
pegou (Caso 1). Um teste e um parecer "verdes" não provam que a spec estava completa: o teste escrito
pelo mesmo agente apenas fixou o que o código fazia. A confiança só aumenta com conferência contra a spec.

---

## Evidências de build, testes e pendências

**Build** (executado em 2026-12-06 após o commit `4caa160`, sem alterar código):
- Java **21.0.12.1** (Amazon Corretto), Maven **3.9.11**, locale `pt_BR`, codificação UTF-8.
- `mvn clean verify`: **1051 testes, 0 falhas, 0 erros, 0 ignorados, BUILD SUCCESS** (28,8 s);
  jar `target/motor-reembolso.jar` com 2.465.725 bytes.
- Contagem por fase: 846 testes ao fim do Desafio 1 (`tasks.md`, T-029 e T-030) e 1051 agora, 205 a mais;
  12 classes de teste novas (129 métodos) e 3 JSON esperados novos.
- Execução anterior (2026-12-06, antes dos commits): mesmo resultado, 1051 / 0 / 0. Nenhuma diferença.
- Jar real, `calcular` com os arquivos do envelope (registrado na T-040 do `tasks.md`):
  `despesas-envelope.json` 1143.26 aprovado e 1314.26 recusado; `despesas-envelope-cc-desconhecido.json`
  373.76 e 250.00 com o aviso `CENTRO_CUSTO_SEM_POLITICA`; exemplo oficial sem opções 585.43 e 1276.41, e
  com `--politica` 351.43 e 1510.41.

**Commits do Desafio 2:**

| Hash | Conteúdo |
|---|---|
| `e1330b3` | `CLAUDE.md` permite arquivos externos do Desafio 2 |
| `c2d5dfd` | spec 2.0, `DECISIONS.md` (D-005, D-006) e `plan.md` 1.4 |
| `9ad4a7e` | os 5 arquivos de `exemplos/envelope/` |
| `e4bf5af` | código e testes, T-031 a T-039 |
| `3e3cf94` | README, `CLAUDE.md` e relatório (T-040) |
| `4caa160` | `tasks.md` com a Fase 6, os hashes e a matriz de cobertura |

**Pendências reais:**
1. **AMB-025 "a confirmar com o financeiro"** (`spec.md`, AMB-025 e seção 10): categoria que o centro de
   custo não declara cai no `padrao`. É a decisão do agente de maior efeito financeiro; reverter muda
   `PoliticaDeReembolso` e os testes de RN-014. Sem confirmação registrada.
2. **Sessões não exportadas:** só existe `docs/sessions/01-preparacao-ambiente.txt`. Faltam as sessões de
   especificação, implementação (T-001 a T-040), envelope e auditoria; sem elas, os trechos de sessão
   citados nos Casos 1 e 2 não podem ser conferidos. Comprovar: `/export` de cada sessão em
   `docs/sessions/NN-descricao`, commitadas.
3. **Publicação:** `main` está 19 commits à frente de `origin/main` (`git status -sb`); `4caa160` e os
   commits do Desafio 2 não foram enviados, e este relatório ainda não está commitado. Nenhum `git push`
   foi feito nesta etapa. Se o fork é público e o link foi enviado: não verificado.
4. **Arquivos de instrução defasados:** `.claude/agents/sdd-reviewer.md` e `.claude/skills/executar-sdd/SKILL.md`
   ainda citam a spec 1.4 e D-001 a D-004 (a vigente é a 2.0, D-001 a D-006). Não foram alterados por ordem
   da autora.
5. **Javadocs de `src/main` com "spec 1.4"** (fixados na T-030) e nomes de método `Rn014*` e `Rn015*` sem o
   prefixo `rnNNN_`: informativos; `@Tag` e `@DisplayName` estão corretos.
6. **Item C** (aprovação manual acima de R$ 500): não implementado, fora de escopo (`spec.md` seção 3, D-006).
7. **Decisões do agente reversíveis pela autora:** AMB-025, AMB-030 (taxa anterior de qualquer idade),
   AMB-031 (código `COTACAO_INDISPONIVEL`), AMB-033 (dois arredondamentos), AMB-036, AMB-039, `moeda` só
   com letras ASCII, ordem dos avisos, e `valor_original` nulo na conversão que dá zero.
