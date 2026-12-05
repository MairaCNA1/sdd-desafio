---
name: executar-sdd
description: Executa tasks do tasks.md do motor de reembolso em Spec Driven Development, uma a uma e na ordem, com testes Maven (Java 21), revisão pelo subagente sdd-reviewer, commit de implementação, registro do hash no tasks.md e commit documental. Use quando o usuário pedir para executar uma task ou um bloco de tasks, por exemplo "/executar-sdd T-006 a T-010".
argument-hint: "[T-006 a T-010]"
disable-model-invocation: true
allowed-tools: Bash(mvn *) Bash(java *) Bash(export JAVA_HOME=*) Bash(export PATH=*) Bash(git status *) Bash(git diff *) Bash(git log *) Bash(git show *) Bash(git add src/*) Bash(git add specs/001-motor-reembolso/tasks.md) Bash(git restore --staged *) Bash(git commit *)
---

# Executar tasks SDD

Bloco autorizado pelo usuário: **$ARGUMENTS**

Se o bloco estiver vazio ou ambíguo, **pare e pergunte** qual task ou intervalo executar. Nunca
execute task fora do bloco autorizado.

## Regras permanentes (valem em todos os passos)

- A fonte da verdade é `specs/001-motor-reembolso/spec.md` (v1.3). O `plan.md` diz como; o
  `tasks.md` diz em que ordem; o `DECISIONS.md` guarda o histórico. Leia o `CLAUDE.md`.
- Stack fixa: Java 21, Maven, Jackson, JUnit 5, `BigDecimal` (escala 2, `HALF_UP`, `compareTo`).
  Sem Spring Boot, banco de dados, interface gráfica, injeção de dependências, biblioteca de log
  ou ferramenta nova.
- Implemente **somente** o escopo da task. Não antecipe tasks seguintes.
- Não altere `spec.md`, `plan.md`, `DECISIONS.md` nem `CLAUDE.md` neste fluxo. Não altere a spec
  em silêncio, nunca. Única exceção: a edição de `README.md` e `CLAUDE.md` que o próprio texto
  da T-030 determina, e só se a T-030 estiver no bloco autorizado (commit `docs(...)` à parte,
  com os arquivos preparados por caminho).
- **Nenhuma task é marcada `[x]` antes de três condições juntas:** testes da task e suíte
  inteira passando, parecer `APROVADO` do `sdd-reviewer` e commit de implementação feito (com
  hash real). Nunca marque por antecipação nem em lote no final.
- Nunca ignore teste falhando para avançar. Nunca use `--no-verify`, nem modo de permissões
  irrestritas, nem desative proteções do Claude Code.
- **Nunca** `git push`. A publicação é revisada pelo usuário.
- **Nunca** `git add .`, `git add -A` ou `git add --all`. Prepare arquivos **por caminho**, e
  nunca `debug.log`, `target/` ou `.claude/settings.local.json`.
- Todo commit referencia uma task. Código e testes: `feat(T-0NN): descrição` (ou
  `test(T-0NN): ...` se o teste for um commit à parte). Atualização do `tasks.md`:
  `docs(tasks): registra conclusao da T-0NN (<hash>)`.

## Ambiente

Antes da primeira task, rode `mvn -v` e confirme **Java 21**. Se o shell usar outro JDK,
defina `JAVA_HOME` e `PATH` para um JDK 21 instalado na máquina (por exemplo, na pasta `.jdks`
do usuário) no mesmo comando que roda o Maven, sem alterar configuração global. Se não houver
JDK 21 acessível, pare e pergunte. Rode `git status --short`: se houver alteração **não
commitada de origem desconhecida** em arquivo que a task vai tocar (inclusive uma implementação
já iniciada), pare e pergunte; não apague, substitua nem refaça. `debug.log` untracked é
esperado e fica de fora.

## Fluxo, para cada task do bloco

1. **Escolher a próxima task pendente.** É a primeira `[ ]` na ordem da seção "Sequência de
   execução" do `tasks.md` que esteja dentro do bloco autorizado. Se a task anterior da
   sequência não estiver `[x]` com hash, pare.
2. **Verificar dependências.** Todas as tasks do campo "Depende de" devem estar `[x]` com hash
   de commit existente (`git log`). Se não, pare e informe.
3. **Ler o necessário.** A task completa (objetivo, "Atende", "Concluída quando", "Verificar"),
   as RN/AMB e decisões D-001/D-002/D-003 que ela cita na spec, as DT do plano que se aplicam, e o
   código existente que ela reaproveita. Se a task exigir algo que não está coberto pela
   spec/plano/tasks, ou a spec for contraditória ou ambígua para o caso, **pare e pergunte**
   (veja "Quando parar").
4. **Implementar só o escopo da task**, reutilizando os tipos existentes. Código em
   `src/main/java/reembolso/...`, núcleo sem Jackson, arquivo ou CLI.
5. **Criar ou atualizar os testes** da task: classe, nomes e `@Tag("RN-0NN")` /
   `@Tag("AMB-0NN")` conforme `plan.md` (seção 6). Valores esperados vêm da spec, nunca gerados
   pelo programa. Um teste por critério de "Concluída quando", mais as bordas da spec.
6. **Rodar os testes** da task (comando do campo "Verificar") e depois a suíte inteira
   (`mvn test`) e `mvn package`. Registre quantidade de testes, falhas e erros.
7. **Corrigir** o que falhar e repetir o passo 6. Após tentativas razoáveis (cerca de três
   ciclos de correção sem progresso), pare e pergunte, com a saída do erro.
8. **Preparar e revisar.** Faça `git status --short` e liste os arquivos da task. Chame o
   subagente **`sdd-reviewer`** (ele só tem leitura, sem shell) informando: o ID da task, a
   lista de arquivos criados e alterados, o resultado de `git diff` e dos arquivos novos, e a
   saída dos testes. Peça o parecer no formato APROVADO / CORREÇÕES NECESSÁRIAS / BLOQUEADO.
9. **Resolver o parecer.** `CORREÇÕES NECESSÁRIAS`: corrija, rode de novo o passo 6 e peça nova
   revisão. `BLOQUEADO`: pare e apresente o parecer ao usuário. Só siga com `APROVADO`. Não
   descarte apontamento sem justificar por escrito.
10. **Commit de implementação.** Confira `git status --short`; prepare **cada arquivo por
    caminho** (`git add src/main/java/... src/test/java/...`; `pom.xml` só se a task o exigir);
    confira com `git diff --cached --name-only` e `git diff --cached --stat` que só entraram os
    arquivos da task: nem `debug.log`, nem `target/`, nem arquivo fora do escopo. Se entrou algo
    indevido, desfaça com `git restore --staged <caminho>` antes de commitar. Commit: `feat(T-0NN): <descrição curta e específica>`.
11. **Registrar no `tasks.md`.** Pegue o hash real (`git log -1 --format=%h`). Em
    `specs/001-motor-reembolso/tasks.md`, na task: troque `[ ]` por `[x]` e preencha o campo
    **Commit** com o hash. Altere só esses dois pontos dessa task. Na matriz de cobertura,
    preencha a coluna Commit de uma regra somente quando **todas** as tasks que a atendem
    estiverem concluídas; senão, deixe vazia.
12. **Commit documental.** `git add specs/001-motor-reembolso/tasks.md` e
    `docs(tasks): registra conclusao da T-0NN (<hash>)`.
13. **Avançar** para a próxima task do bloco autorizado, voltando ao passo 1. Ao esgotar o
    bloco, pare e entregue o relatório.

## Quando parar e pedir decisão ao usuário

- Contradição, lacuna ou ambiguidade na spec/plano/tasks que afete a task.
- Necessidade de mudar uma regra de negócio, ou o código revelar regra não documentada
  (se o usuário explicar uma regra fora da spec, isso é bug de spec: pare antes de codar).
- Testes seguem falhando após tentativas razoáveis.
- A task exige trabalho fora do escopo aprovado, ou de outra task.
- Há alterações preexistentes de origem desconhecida que poderiam ser sobrescritas.
- Parecer do revisor `BLOQUEADO`.
- Qualquer ação que exija `git push`, alterar a spec, ou contornar proteção do Claude Code.

Ao parar, diga o que foi feito, o que está pendente e o que precisa ser decidido. Não deixe
commit parcial: se a task não terminou, não commite nem marque `[x]`.

## Relatório ao final do bloco

Apresente, em tabela ou lista curta:

- Tasks concluídas, com o hash do commit de implementação e o do commit documental.
- Testes executados e resultado (suíte inteira: total, falhas, erros) e `mvn package`.
- Pareceres do `sdd-reviewer` (um por task) e o que foi corrigido por causa deles.
- Problemas encontrados, decisões técnicas tomadas e pendências de decisão do usuário.
- Estado do Git (`git status --short`) e lembrete de que **nenhum push foi feito**.
