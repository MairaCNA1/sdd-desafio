# CLAUDE.md

> Este arquivo é lido pelo Claude Code no início de toda sessão. É onde moram as
> convenções que você não quer repetir em todo prompt. Mantenha curto.

## O projeto

Motor de cálculo de reembolso de despesas corporativas. CLI que lê um JSON de
despesas e emite um JSON com o valor reembolsável e a justificativa de cada item.

## Fonte da verdade

`specs/001-motor-reembolso/spec.md` define **o que** o sistema faz.
`specs/001-motor-reembolso/plan.md` define **como**.
`specs/001-motor-reembolso/tasks.md` define **em que ordem**.

Quando o código e a spec discordarem, a spec está certa e o código é o bug —
a menos que a spec esteja errada, e nesse caso corrigimos a spec primeiro e
registramos em `DECISIONS.md`.

**Antes de implementar qualquer coisa, leia a task correspondente em `tasks.md`.**
Se o que eu pedi não está coberto por nenhuma task, me avise em vez de implementar.

## Regras de trabalho

- Toda regra de negócio vive na spec, não no chat e não em comentário de código.
- Se eu te explicar uma regra que não está na spec, **pare e me diga isso** antes
  de escrever código. Isso é um bug de spec.
- Todo commit referencia uma task: `feat(T-003): <descrição>`.
  Mudanças de documentação: `docs(spec):`, `docs(plan):`, `docs(tasks):`.
- Nenhuma regra de negócio entra sem teste.

## Stack e comandos

- Linguagem e build: Java 21, Maven 3.9.11.
- Bibliotecas: Jackson (`jackson-databind` 2.19.4) para JSON, JUnit 5 (5.12.2) para testes;
  versões fixadas no `pom.xml`.
- Interface: CLI `calcular --input despesas.json --output resultado.json [--politica politica.json] [--cambio cambio.json]`
  (pacote base `reembolso`; artefato `target/motor-reembolso.jar`, jar único com as dependências).
- Códigos de saída da CLI: 0 sucesso, 1 entrada inválida, 2 uso incorreto, 3 erro de gravação
  ou interno (`plan.md`, DT-007).

**Comandos verificados** (T-030; rodados com Java 21 e Maven 3.9.11, no Windows). O Maven precisa
rodar com JDK 21: confira `mvn -v`.

- Build, testes e jar: `mvn clean verify` (ou `mvn package`); gera `target/motor-reembolso.jar`
- Testes: `mvn test`; por regra: `mvn test -Dgroups=RN-005`; uma classe: `mvn test -Dtest=CliTest`
- Rodar: `java -jar target/motor-reembolso.jar calcular --input exemplos/despesas-exemplo.json --output resultado.json`
- Com política e câmbio (T-040): `java -jar target/motor-reembolso.jar calcular --input exemplos/envelope/despesas-envelope.json --politica exemplos/envelope/politica-v4.json --cambio exemplos/envelope/cambio.json --output resultado-envelope.json`
- Lint/format: nenhum definido; não adicionar ferramenta sem task.

## Fonte da verdade e rastreabilidade

- A `spec.md` **versão 2.0** é a fonte da verdade das regras de negócio
  (RN-001 a RN-016, AMB-001 a AMB-039). O `plan.md` diz como; ele não cria regra.
- Não altere nenhuma regra de negócio sem decisão documentada: primeiro a spec, depois um
  registro no `DECISIONS.md`, depois tasks e código. Decisões vigentes: D-001 a D-006.
- Mantenha a cadeia **RN → task → commit → teste**: cada task cita as RN/AMB que atende; cada
  commit cita a task (`feat(T-003): ...`, `test(T-003): ...`); cada teste leva
  `@Tag("RN-0NN")` (e `@Tag("AMB-0NN")` quando cobre ambiguidade) e nome que começa pelo ID da
  regra. Ao concluir uma task, marque-a em `tasks.md` com o hash do commit e atualize a matriz
  de cobertura.
- O resultado esperado do exemplo oficial é escrito à mão a partir da tabela 7.1 da spec,
  nunca gerado pelo programa.

## Convenções de código

- O núcleo (regras) não depende de JSON, arquivo nem CLI; validação de despesa é regra de
  negócio e mora no núcleo (`plan.md`, DT-002). A ordem das regras é a da seção 8 da spec,
  declarada em um só lugar (DT-001).
- Política em objetos imutáveis (`Politica`: limites por categoria, fator 1,50, limiar 100,00;
  `PoliticaDeReembolso`: padrão e tabelas por centro de custo). A v3 (60/80/250) é a política embutida
  usada sem `--politica`; os limites da v4 vêm do arquivo (D-005), nunca do código. Câmbio em
  `TabelaDeCambio`, lido de arquivo (D-006). Nada de números mágicos espalhados.
- Entrada inválida: despesa inválida é recusada com `DADOS_INVALIDOS` sem derrubar as demais;
  erro de arquivo gera mensagem legível em `stderr` e nenhuma saída gravada.
- Leitura e escrita sempre em UTF-8 explícito; saída determinística, gravada só em sucesso.
- Valores monetários: `java.math.BigDecimal` com escala 2 e `RoundingMode.HALF_UP`;
  comparar com `compareTo`, nunca `equals`; criar a partir do texto do JSON. Nunca `double`
  nem `float` em valor monetário. Saída com duas casas (`60.00`), escrita via `JsonGenerator`.

## Fora de escopo

- O que a seção 3 da `spec.md` declara fora de escopo.
- Spring Boot, banco de dados, interface gráfica, framework de injeção de dependências,
  biblioteca de log. (O arquivo externo de política e a tabela de câmbio, exigidos pelo
  Desafio 2, deixam de estar fora de escopo; o formato e as regras estão na spec 2.0, não neste arquivo.)
- Qualquer regra, campo ou funcionalidade que não esteja na spec 2.0: se parecer necessária,
  pare e me avise (é bug de spec).
